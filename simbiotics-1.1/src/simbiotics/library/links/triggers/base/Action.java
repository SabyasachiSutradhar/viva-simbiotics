package simbiotics.library.links.triggers.base;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;

/**
 * Created by jonny on 14/11/17.
 */
public abstract class Action {
    protected iAgent agent;

    @DomainBinding(target="actions")
    public String action_id = "";

    @TypeBinding(type="actions")
    public String action_type = "general";

    public abstract void execute();
    public abstract Action getCopy();

    public Action(String action_type){
        this.action_type = action_type;
        this.action_id = action_type;
    }

    public iAgent getAgent(){
        return agent;
    }

    public void setAgent(iAgent agent){
        this.agent = agent;
    }

    public void setActionId(String action_id){
        this.action_id = action_id;
    }

    public String getActionId(){
        return action_id;
    }

    public String getActionType(){
        return action_type;
    }

    public void init(){}
}
