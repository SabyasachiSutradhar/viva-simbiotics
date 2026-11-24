package simbiotics.library.links.triggers.conditions;

import simbiotics.library.links.triggers.base.Condition;

/**
 * Created by jonny on 30/01/18.
 */
public class cStateVsState extends Condition {

    public String state_id = "";
    public String relation = "";
    public double value = 0;


    public cStateVsState(){
        super("state_vs_state");
    }
    public cStateVsState(String state_id, String relation, double value){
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
        return new cStateVsState(state_id, relation, value);
    }
}
