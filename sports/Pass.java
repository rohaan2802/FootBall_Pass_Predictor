package sports;

import java.util.ArrayList;
import java.util.List;


public class Pass {

	// the time of the pass
	public long timeStart;
	public long timeEnd;
	public int matchId;
	
	// who sends and receives
	public int senderId;
	public int receiverId;
	public Player sender;
	public Player receiver;
	
	// the players on the field at that time that may receive the ball
	// (it excludes the sender)
	public List<Player> potentialReceivers = new ArrayList<Player>();
	public List<Player> potentialReceiversSameTeam = new ArrayList<Player>();
	public List<Player> potentialReceiversOtherTeam = new ArrayList<Player>();
	
	// Indicate if the corner of the sender team should be on the left side of the pitch 
	public boolean senderIsLeftSide;
	// The leftmost player in the field
	public Player leftMostPlayer;

	/** Snapshot of all 28 player (x,y) pairs; 0 when off-pitch. Used for match clustering. */
	public double[] formationSnapshot = new double[56];

	@Override
	public String toString() {
		StringBuffer buffer = new StringBuffer();
		buffer.append("time from: " + timeStart + " to: " + timeEnd + " ");
		buffer.append(" sender: " + senderId + " receiver: " + receiverId + " ");
		
		return buffer.toString();
	}

	
}




