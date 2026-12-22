package gg.fotia.enchantment.mining;

import org.bukkit.block.BlockFace;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** 逐个生成相对坐标，按成功破坏的方块扩展矿脉，不预先访问或缓存整片世界。 */
final class BlockCursor {
    enum Shape { BLOCK, CUBE, SPHERE, LINE, PLANE, TUNNEL, VEIN }

    record Offset(int x, int y, int z) {
        static final Offset CENTER = new Offset(0, 0, 0);
    }

    private final Shape shape;
    private final BlockFace face;
    private final int radius;
    private final int side;
    private final int total;
    private final int centerIndex;
    private int index;
    private final ArrayDeque<Offset> vein;
    private final Set<Offset> visited;

    BlockCursor(Shape shape, int radius, int depth, BlockFace face) {
        this.shape = shape;
        this.radius = radius;
        this.face = face;
        this.side = radius * 2 + 1;
        this.total = switch (shape) {
            case BLOCK -> 1;
            case LINE -> side;
            case PLANE -> side * side;
            case TUNNEL -> side * side * depth;
            case CUBE, SPHERE -> side * side * side;
            case VEIN -> 0;
        };
        centerIndex = shape == Shape.TUNNEL ? side * side / 2 : total / 2;
        if (shape == Shape.VEIN) {
            vein = new ArrayDeque<>();
            visited = new HashSet<>();
            visited.add(Offset.CENTER);
            expand(Offset.CENTER);
        } else {
            vein = null;
            visited = null;
        }
    }

    boolean isSingle() {
        return total == 1;
    }

    boolean hasNext() {
        return vein != null ? !vein.isEmpty() : index < total;
    }

    Offset next() {
        if (vein != null) return vein.removeFirst();
        // 中心先行，少量种子或较小的 max-blocks 也能优先补上玩家挖开的那一格。
        int current = index == 0 ? centerIndex : index <= centerIndex ? index - 1 : index;
        index++;
        int a = current % side - radius;
        int b = current / side % side - radius;
        int layer = current / (side * side);
        return switch (shape) {
            case LINE -> new Offset(0, a, 0);
            case BLOCK -> Offset.CENTER;
            case CUBE -> new Offset(a, b, layer - radius);
            case SPHERE -> {
                int c = layer - radius;
                yield a * a + b * b + c * c <= radius * radius ? new Offset(a, b, c) : null;
            }
            case PLANE, TUNNEL -> {
                if (face.getModY() != 0) yield new Offset(a, layer * face.getModY(), b);
                if (face.getModX() != 0) yield new Offset(layer * face.getModX(), b, a);
                yield new Offset(a, b, layer * face.getModZ());
            }
            case VEIN -> throw new IllegalStateException();
        };
    }

    void expand(Offset origin) {
        if (vein == null) return;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    Offset next = new Offset(origin.x + x, origin.y + y, origin.z + z);
                    if (visited.add(next)) vein.addLast(next);
                }
            }
        }
    }
}
