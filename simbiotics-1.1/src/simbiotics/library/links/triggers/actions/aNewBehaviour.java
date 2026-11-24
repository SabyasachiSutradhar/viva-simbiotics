package simbiotics.library.links.triggers.actions;

import simbiotics.core.model.World;
import simbiotics.library.links.triggers.base.Action;

/**
 * Created by jonny on 30/01/18.
 */
public class aNewBehaviour extends Action {

    public String behaviour_id = "";

    public aNewBehaviour(){
        super("new_behaviour");
    }
    public aNewBehaviour(String behaviour_id){
        this();
        this.behaviour_id = behaviour_id;
    }

    @Override
    public void execute(){
        World.getInstance().addBehaviourToAgent(agent, behaviour_id);
    }

    @Override
    public Action getCopy(){
        aNewBehaviour new_behaviour = new aNewBehaviour(behaviour_id);
        new_behaviour.agent = agent;
        new_behaviour.action_id = action_id;
        return new_behaviour;
    }
}
