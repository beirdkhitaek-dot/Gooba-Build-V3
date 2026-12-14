package ru.avdeeeeeva.module.impl.combat.aura;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.avdeeeeeva.module.impl.combat.aura.rotation.HvHRotation;
import ru.avdeeeeeva.module.impl.combat.aura.rotation.MatrixRotation;
import ru.avdeeeeeva.module.impl.combat.aura.rotation.NeuroRotation;
import ru.avdeeeeeva.module.impl.combat.aura.rotation.SnapRotation;
import ru.avdeeeeeva.module.impl.combat.aura.rotation.UniversalRotation;

@Environment(EnvType.CLIENT)
public enum RotationType {
   UNIVERSAL("Universal", new UniversalRotation()),
   GRIM("Grim", new MatrixRotation()),
   SNAP("Snap", new SnapRotation()),
   NEURO("Neuro", new NeuroRotation()),
   HVH("HvH", new HvHRotation());

   private final String name;
   private final RotationAura rotation;

   public String getName() {
      return this.name;
   }

   public RotationAura getRotation() {
      return this.rotation;
   }

   private RotationType(final String name, final RotationAura rotation) {
      this.name = name;
      this.rotation = rotation;
   }
}
