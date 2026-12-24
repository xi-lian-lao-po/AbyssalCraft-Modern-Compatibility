package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

final class RemnantData {
    static final List<String> NAMES = List.of("remnant", "remnant_librarian", "remnant_priest", "remnant_blacksmith",
            "remnant_butcher", "remnant_banker", "remnant_master_blacksmith");
    static final List<String> SOUNDS = List.of("remnant.scream", "remnant.yes", "remnant.no", "remnant.priest.chant", "shadow.death");
    static List<String> phrases;

    static void initialize(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (!node.name.endsWith("/EntityRemnant")) throw new IllegalArgumentException(node.name);
        var method = node.methods.stream().filter(m -> m.name.equals("getInsult") && m.desc.equals("(I)Ljava/lang/String;"))
                .findFirst().orElseThrow();
        var values = new ArrayList<String>();
        for (var op : method.instructions)
            if (op instanceof LdcInsnNode ldc && ldc.cst instanceof String message && message.contains("%s")) values.add(message);
        if (values.size() != 3) throw new IllegalArgumentException("Unexpected Remnant dialogue");
        phrases = List.copyOf(values);
    }
}
