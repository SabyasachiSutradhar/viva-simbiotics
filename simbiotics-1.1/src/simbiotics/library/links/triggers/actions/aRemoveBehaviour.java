package simbiotics.library.links.triggers.actions;

import simbiotics.core.model.World;
import simbiotics.library.links.triggers.base.Action;

/**
 * Created by jonny on 30/01/18.
 */
public class aRemoveBehaviour extends Action {

    public String behaviour_id = "";

    public aRemoveBehaviour(){
        super("remove_behaviour");
    }

    public aRemoveBehaviour(String behaviour_id){
        this();
        this.behaviour_id = behaviour_id;
    }

    @Override
    public void execute(){
        World.getInstance().removeBehaviourFromAgent(agent, behaviour_id);
    }

    @Override
    public Action getCopy(){
        aRemoveBehaviour new_behaviour = new aRemoveBehaviour(behaviour_id);
        new_behaviour.agent = agent;
        new_behaviour.action_id = action_id;
        return new_behaviour;
    }
}
