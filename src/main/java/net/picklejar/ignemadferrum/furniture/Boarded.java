package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public interface Boarded {
    record Layout(int along, int rows, float gap, float room, float... boards) {
        public int perBoard() {
            return along * rows;
        }

        public int cells() {
            return perBoard() * boards.length;
        }

        public float board(int cell) {
            return boards[cell / perBoard()];
        }

        private static double measure(Direction way, double x, double z) {
            return way.getAxis() == Direction.Axis.X ? (way.getStepX() > 0 ? x : 1 - x) : (way.getStepZ() > 0 ? z : 1 - z);
        }

        public int cellAt(Direction facing, double x, double y, double z) {
            int board = 0;
            for (int b = 1; b < boards.length; b++) {
                if (y >= boards[b] - 1.0 / 16) {
                    board = b;
                }
            }
            int a = Math.clamp((int) Math.floor(measure(facing.getClockWise(), x, z) * along), 0, along - 1);
            int row = Math.clamp((int) Math.floor(measure(facing, x, z) * rows), 0, rows - 1);
            return board * perBoard() + a * rows + row;
        }

        public double[] spot(Direction facing, int cell) {
            int inBoard = cell % perBoard();
            double a = (inBoard / rows + 0.5) / along - 0.5;
            double c = (inBoard % rows - (rows - 1) / 2.0) * gap;
            Direction side = facing.getClockWise();
            return new double[] {0.5 + side.getStepX() * a + facing.getStepX() * c, 0.5 + side.getStepZ() * a + facing.getStepZ() * c};
        }
    }

    Layout layout();

    default Direction facing(BlockState state) {
        return Direction.NORTH;
    }
}
