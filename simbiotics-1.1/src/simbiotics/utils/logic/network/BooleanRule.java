package simbiotics.utils.logic.network;

import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.logic.operators.BooleanOperator;

/**
 * Created by jonny on 14/11/17.
 */
public class BooleanRule {

    @DomainBinding(target="states")
    public String state_a = "";

    public String transition = "";

    @DomainBinding(target="states")
    public String state_b = "";

    public String operator = "";

    public BooleanRule(){}
    public BooleanRule(String state_a, String transition, String state_b){
        this(state_a, transition, state_b, BooleanOperator.AND.toString());
    }
    public BooleanRule(String state_a, String transition, String state_b, String operator){
        this.state_a = state_a;
        this.transition = transition;
        this.state_b = state_b;
        this.operator = operator;
    }

    public BooleanRule getCopy(){
        return new BooleanRule(state_a, transition, state_b, operator);
    }
}
