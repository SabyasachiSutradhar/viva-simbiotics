package simbiotics.library.links.triggers.base;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;

/**
 * Created by jonny on 14/11/17.
 */
public abstract class Condition {
    public iAgent agent;

    @DomainBinding(target="conditions")
    public String condition_id = "";

    @TypeBinding(type="conditions")
    public String condition_type = "";

    public abstract boolean isTrue();
    public abstract Condition getCopy();

    public Condition(String condition_type){
        this.condition_type = condition_type;
        this.condition_id = condition_type;
    }

    public iAgent getAgent(){
        return agent;
    }

    public void setAgent(iAgent agent){
        this.agent = agent;
    }

    public void setConditionId(String condition_id){
        this.condition_id = condition_id;
    }

    public String getConditionId(){
        return condition_id;
    }

    public String getConditionType(){
        return condition_type;
    }
}
