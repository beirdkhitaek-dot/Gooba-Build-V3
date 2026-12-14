// The surface under a pixel, rebuilt from the depth buffer, for full-screen passes over the finished world.
// Import it after declaring DepthSampler and the DynamicTransforms block; ModelViewMat must be
// inverse(projection * camera rotation), mapping the screen to camera-relative world space.
//
// Depth is read as the distance from the far end, (d - 1), which float holds exactly, so the camera-relative position
// keeps all the precision the depth buffer has (the plain matrix product loses it in w, worse with distance).
// The facing comes from the four neighbours: on each screen axis the side whose next two pixels continue this pixel's
// plane (so edges, corners and things in front never bend it), measured over two pixels for less noise. Near-axis
// facings snap to the exact block axis. `trust` says how far it can be believed (edges, slivers, far away), so
// effects that hang on it can fade to something neutral instead of speckling.

struct Surface {
    vec3 pos;      // camera-relative world position
    vec3 normal;   // unit, facing the camera; exact block axis where the surface is (near) axis-aligned
    float trust;   // 0..1
    float dist;    // linear view depth (blocks along the view axis)
    float pixel;   // how much surface (blocks) one pixel covers here
};

const float DS_ULP = 1.0 / 16777216.0;   // one step of a 24-bit depth buffer (and of a float just below 1)

vec4 dsHomog(vec2 uv, float d) {
    vec2 ndc = uv * 2.0 - 1.0;
    return ModelViewMat[0] * ndc.x + ModelViewMat[1] * ndc.y + (ModelViewMat[3] + ModelViewMat[2]) + ModelViewMat[2] * (2.0 * (d - 1.0));
}

/** Camera-relative world position of depth d at screen uv (0..1). */
vec3 dsPos(vec2 uv, float d) {
    vec4 p = dsHomog(uv, d);
    return p.xyz / p.w;
}

float dsFetch(ivec2 p, ivec2 size) {
    return texelFetch(DepthSampler, clamp(p, ivec2(0), size - 1), 0).r;
}

vec2 dsUv(ivec2 p, ivec2 size) {
    return (vec2(p) + 0.5) / vec2(size);
}

/** The tangent along one screen axis (o = one pixel step), and how far it can be trusted. */
vec4 dsTangent(ivec2 px, ivec2 o, ivec2 size, float d0, vec3 p0, float z0) {
    float dp1 = dsFetch(px + o, size), dp2 = dsFetch(px + 2 * o, size);
    float dm1 = dsFetch(px - o, size), dm2 = dsFetch(px - 2 * o, size);
    bool inP = all(lessThan(px + 2 * o, size)) && all(greaterThanEqual(px + 2 * o, ivec2(0)));
    bool inM = all(lessThan(px - 2 * o, size)) && all(greaterThanEqual(px - 2 * o, ivec2(0)));
    // how far this pixel is off the line through the next two on each side (depth is linear on screen across a plane;
    // the differences of nearby depths are exact in float)
    float eP = inP && dp2 < 1.0 ? abs(2.0 * dp1 - dp2 - d0) : 1.0;
    float eM = inM && dm2 < 1.0 ? abs(2.0 * dm1 - dm2 - d0) : 1.0;
    float tolP = 6.0 * DS_ULP + 0.06 * abs(dp1 - d0), tolM = 6.0 * DS_ULP + 0.06 * abs(dm1 - d0);
    bool planeP = eP <= tolP, planeM = eM <= tolM;
    if (planeP || planeM) {
        bool useP = planeP && (!planeM || eP <= eM);
        vec3 t = useP ? dsPos(dsUv(px + 2 * o, size), dp2) - p0 : p0 - dsPos(dsUv(px - 2 * o, size), dm2);
        return vec4(t * 0.5, 1.0);
    }
    // a sliver (an edge, a corner, something thin): the neighbour nearest in linear depth, one pixel away
    vec4 hP = dsHomog(dsUv(px + o, size), dp1), hM = dsHomog(dsUv(px - o, size), dm1);
    float zP = 1.0 / hP.w, zM = 1.0 / hM.w;
    bool useP = abs(zP - z0) < abs(zM - z0) && dp1 < 1.0 || dm1 >= 1.0;
    vec3 t = useP ? hP.xyz / hP.w - p0 : p0 - hM.xyz / hM.w;
    // usually right, but a sliver one pixel thick cannot say which of its faces it shows, and the nearer neighbour may
    // still be across an edge (a pixel on its own)
    float jump = min(abs(zP - z0), abs(zM - z0)) / z0;
    return vec4(t, 0.6 * (1.0 - smoothstep(0.04, 0.2, jump)));
}

/** The surface seen at pixel px (gl_FragCoord.xy). Not for sky pixels. */
Surface dsSurface(ivec2 px) {
    ivec2 size = textureSize(DepthSampler, 0);
    float d0 = dsFetch(px, size);
    vec4 h0 = dsHomog(dsUv(px, size), d0);
    vec3 p0 = h0.xyz / h0.w;
    float z0 = 1.0 / h0.w;
    vec4 tx = dsTangent(px, ivec2(1, 0), size, d0, p0, z0);
    vec4 ty = dsTangent(px, ivec2(0, 1), size, d0, p0, z0);
    vec3 n = cross(tx.xyz, ty.xyz);
    float nl = length(n);
    n = nl > 1.0e-12 ? n / nl : -normalize(p0);
    if (dot(n, p0) > 0.0) n = -n;
    // blocks are boxes: a facing within ~20 degrees of an axis is that axis exactly
    vec3 a = abs(n);
    float m = max(a.x, max(a.y, a.z));
    vec3 axis = a.y >= m ? vec3(0.0, sign(n.y), 0.0) : (a.x >= m ? vec3(sign(n.x), 0.0, 0.0) : vec3(0.0, 0.0, sign(n.z)));
    n = normalize(mix(n, axis, smoothstep(0.88, 0.94, m)));
    // how much one pixel covers across the view at this depth, and on the surface
    vec2 lateral = vec2(length(ModelViewMat[0].xyz) / float(size.x), length(ModelViewMat[1].xyz) / float(size.y)) * 2.0 * z0;
    float facing = max(abs(dot(n, normalize(p0))), 0.08);
    float pixel = 0.5 * length(lateral) * sqrt(0.5 + 0.5 / (facing * facing));
    // the depth buffer's own grain, in blocks along the view at this depth, and how far it can tilt the facing over the
    // two-pixel baseline (only its part across the surface counts)
    float grain = 3.0 * DS_ULP * 2.0 * abs(ModelViewMat[2].w) * z0 * z0;
    float wobble = grain * facing / (2.0 * min(lateral.x, lateral.y));
    float trust = tx.w * ty.w * (1.0 - smoothstep(0.12, 0.35, wobble));
    Surface s;
    s.pos = p0;
    s.normal = n;
    s.trust = trust;
    s.dist = z0;
    s.pixel = pixel;
    return s;
}

/** A face's own 2D coordinates: tops and bottoms x/z, walls along themselves and up. */
vec2 dsFaceUv(vec3 world, vec3 n) {
    vec3 a = abs(n);
    return a.y >= max(a.x, a.z) ? world.xz : (a.x >= a.z ? world.zy : world.xy);
}

/** Which plane a face lies in, along its facing, steady to 1/16 of a block (slabs, carpets and paths included). */
float dsFaceLayer(vec3 world, vec3 n) {
    vec3 a = abs(n);
    float c = a.y >= max(a.x, a.z) ? world.y : (a.x >= a.z ? world.x : world.z);
    return floor(c * 16.0 + 0.5) / 16.0;
}
