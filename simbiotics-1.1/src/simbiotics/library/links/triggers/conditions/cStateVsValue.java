package simbiotics.library.links.triggers.conditions;

import simbiotics.library.links.triggers.base.Condition;

/**
 * Created by jonny on 30/01/18.
 */
public class cStateVsValue extends Condition {

    public String state_id = "";
    public String relation = "";
    public double value = 0;


    public cStateVsValue(){
        super("state_vs_value");
    }
    public cStateVsValue(String state_id, String relation, double value){
        this();
        this.state_id = state_id;
        this.relation = relation;
        this.value = value;
    }


    @Override
    public boolean isTrue(){
        double state = (double)agent.getState(state_id).getValue();

        if(relation.equals(">")){
            return state > value;
        }else if(relation.equals("<")){
            return state < value;
        }else if(relation.equals(">=")){
            return state >= value;
        }else if(relation.equals("<=")){
            return state <= value;
        }
        return false;
    }

    @Override
    public Condition getCopy(){
        return new cStateVsValue(state_id, relation, value);
    }
}
