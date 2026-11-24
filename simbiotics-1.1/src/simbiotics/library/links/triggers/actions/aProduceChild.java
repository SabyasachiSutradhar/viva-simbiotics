package simbiotics.library.links.triggers.actions;

import simbiotics.core.model.World;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.utils.maths.Maths;

/**
 * Created by jonny on 30/01/18.
 */
public class aProduceChild extends Action {

    public String species_id = "";
    public double range = 1.5;
    public boolean force_child_position = false;
    public double child_x = 0;
    public double child_y = 0;
    public double child_z = 0;

    public aProduceChild(){
        super("produce_child");
    }

    public aProduceChild(String species_id){
        this();
        this.species_id = species_id;
    }

    @Override
    public void execute(){
        double[] position = force_child_position ? generateFreePosition() : generateForcedPosition();
        World.getInstance().spawnCell(species_id, position);
    }

    public double[] generateForcedPosition(){
        double[] position = agent.getPosition();
        double[] child_position = new double[]{position[0] + child_x, position[1] + child_y, position[2] + child_z};
        if(!World.getInstance().positionIsVacant(child_position))
            child_position = new double[]{position[0] - child_x, position[1] - child_y, position[2] - child_z};
        if(!World.getInstance().positionIsVacant(child_position))
            child_position = generateFreePosition();
        return child_position;
    }
    public double[] generateFreePosition(){
        double[] position = agent.getPosition();
        while(!World.getInstance().positionIsAvailable(position))
            position = Maths.offsetPosition(agent.getPosition(), agent.getGeometry().getRadius());

        return position;
    }

    @Override
    public Action getCopy(){
        aProduceChild action = new aProduceChild(species_id);
        action.action_id = action_id;
        action.action_type = action_type;
        action.child_x = child_x;
        action.child_y = child_y;
        action.child_z = child_z;
        return action;
    }
}
