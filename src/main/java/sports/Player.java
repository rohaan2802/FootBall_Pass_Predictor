package sports;

/** Immutable player location from one pass snapshot, expressed in centimetres. */
public final class Player {
    public final int id;
    public final double x;
    public final double y;

    public Player(int id, double x, double y) {
        this.id = id;
        this.x = x;
        this.y = y;
    }

    public double distanceTo(Player other) {
        return MainPassPredictor.calculateDistance(x, y, other.x, other.y);
    }

    @Override
    public String toString() {
        return "Player " + id + " (" + Math.round(x) + ", " + Math.round(y) + ")";
    }
}
