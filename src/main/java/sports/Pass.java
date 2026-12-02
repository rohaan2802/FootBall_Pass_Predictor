package sports;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One recorded pass event and the on-pitch tracking snapshot attached to it. */
public final class Pass {
    public final long timeStart;
    public final long timeEnd;
    public final int senderId;
    public final int receiverId;
    public final List<Player> players;
    public final double[] formationSnapshot;
    public int matchId;

    public Pass(long timeStart, long timeEnd, int senderId, int receiverId,
                List<Player> players, double[] formationSnapshot) {
        this.timeStart = timeStart;
        this.timeEnd = timeEnd;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.players = Collections.unmodifiableList(new ArrayList<Player>(players));
        this.formationSnapshot = formationSnapshot.clone();
    }

    public Player player(int id) {
        for (Player player : players) {
            if (player.id == id) {
                return player;
            }
        }
        return null;
    }

    public Player sender() {
        return player(senderId);
    }

    public Player receiver() {
        return player(receiverId);
    }

    public List<Player> sameTeamCandidates() {
        List<Player> candidates = new ArrayList<Player>();
        for (Player player : players) {
            if (player.id != senderId && MainPassPredictor.sameTeam(senderId, player.id)) {
                candidates.add(player);
            }
        }
        return candidates;
    }

    public List<Player> opponents() {
        List<Player> opponents = new ArrayList<Player>();
        for (Player player : players) {
            if (!MainPassPredictor.sameTeam(senderId, player.id)) {
                opponents.add(player);
            }
        }
        return opponents;
    }
}
