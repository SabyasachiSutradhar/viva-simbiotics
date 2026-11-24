package simbiotics.library.links.triggers.actions;

import simbiotics.library.links.triggers.base.Action;

/**
 * Created by jonny on 30/01/18.
 */
public class aBehaviourActivity extends Action {

    public String behaviour_id = "";
    public boolean active = true;

    public aBehaviourActivity(){
        super("behaviour_activity");
    }
    public aBehaviourActivity(String behaviour_id, boolean active){
        this();
        this.behaviour_id = behaviour_id;
        this.active = active;
    }

    @Override
    public void execute(){
        agent.getCellModule(behaviour_id).setActive(active);
    }

    @Override
    public Action getCopy(){
        aBehaviourActivity new_behaviour = new aBehaviourActivity(behaviour_id, active);
        new_behaviour.agent = agent;
        new_behaviour.action_id = action_id;
        return new_behaviour;
    }
}
