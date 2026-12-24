package com.hp.compat.mod_abyssalcraft_modern_compat;

import java.util.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

final class MaterializerText {
    static List<List<String>> lines;

    static void initialize(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (!node.name.equals("com/shinoow/abyssalcraft/common/blocks/tile/TileEntityMaterializer"))
            throw new IllegalArgumentException(node.name);
        var method = node.methods.stream().filter(m -> m.name.equals("clippyQuote") && m.desc.equals("()V"))
                .findFirst().orElseThrow();
        var quotes = new ArrayList<List<String>>();
        for (var op : method.instructions) {
            if (!(op instanceof MethodInsnNode call) || !call.owner.equals(node.name) || !call.name.equals("setDisplayName")) continue;
            int count = switch (call.desc) {
                case "(Ljava/lang/String;)V" -> 1;
                case "(Ljava/lang/String;Ljava/lang/String;)V" -> 2;
                default -> throw new IllegalArgumentException(call.desc);
            };
            var value = call.getPrevious();
            var pair = new ArrayList<String>();
            for (int i = 0; i < count; i++) {
                if (!(value instanceof LdcInsnNode literal && literal.cst instanceof String line))
                    throw new IllegalArgumentException("Invalid materializer label");
                pair.add(0, line);
                value = value.getPrevious();
            }
            quotes.add(List.copyOf(pair));
        }
        if (quotes.size() != 7) throw new IllegalArgumentException("Unexpected materializer labels");
        lines = List.copyOf(quotes);
    }
}
