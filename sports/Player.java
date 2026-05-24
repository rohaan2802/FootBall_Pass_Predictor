package sports;



public class Player {
	int id;
	double x;
	double y;
	double distanceToSender;
	double distanceToClosestOppositeTeamPlayer;
	double numberOppositeTeamPlayerWhithinRadius;
	
	double score;
	
	@Override 
	public String toString() {
		StringBuffer buffer = new StringBuffer();
		buffer.append("(id: " + id + " x: " + x + " y: " + y 
				+ " dist to sender: " + distanceToSender + 
				 " dist to closest opposite team player: " + distanceToClosestOppositeTeamPlayer + ")");
		return buffer.toString();
	}
}
