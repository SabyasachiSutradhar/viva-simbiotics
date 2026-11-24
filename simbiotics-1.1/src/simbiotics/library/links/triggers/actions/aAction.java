package simbiotics.library.links.triggers.actions;

import simbiotics.plugs.interfaces.iState;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.library.links.triggers.base.TriggerManager;

/**
 * Created by jonny on 30/01/18.
 */
public class aAction extends Action {

    public String lhs = "";
    public String operator = "";
    public String rhs = "";

    private String lhs_type = "STATE";
    private String rhs_type = "STATE";


    public aAction(){
        super("general_action");
    }
    public aAction(String lhs, String operator, String rhs){
        this();
        lhs = lhs.replace(" ", "");
        operator = operator.replace(" ", "");
        rhs = rhs.replace(" ", "");
        this.lhs = lhs;
        this.operator = operator;
        this.rhs = rhs;

        // WORK OUT TYPES
        if(TriggerManager.isStaticProperty(lhs))
            lhs_type = "PROPERTY";
        else if(TriggerManager.isNumeric(lhs))
            lhs_type = "VALUE";
        else if(TriggerManager.isBoolean(lhs))
            lhs_type = "BOOLEAN";

        if(TriggerManager.isStaticProperty(rhs))
            rhs_type = "PROPERTY";
        else if(TriggerManager.isNumeric(rhs))
            rhs_type = "VALUE";
        else if(TriggerManager.isBoolean(rhs))
            rhs_type = "BOOLEAN";
    }

    @Override
    public void execute(){

        // GET VALUE OBJECT
        Object rhs_value = null;

        if(lhs_type.equals("STATE")){
            if(rhs_type.equals("STATE"))
                rhs_value = agent.getState(rhs).getValue();

            if(rhs_type.equals("BOOLEAN") || rhs_type.equals("VALUE"))
                rhs_value = rhs;

            iState state = agent.getState(lhs);
            if(operator.equals("="))
                if(rhs_type.equals("BOOLEAN"))
                    state.setActive(Boolean.valueOf(String.valueOf(rhs_value)));
                else
                    state.setValue(Double.valueOf(String.valueOf(rhs_value)));
            else if(operator.equals("+"))
                state.setValue(Double.valueOf(String.valueOf(state.getValue())) + Double.valueOf(String.valueOf(rhs_value)));
            else if(operator.equals("-"))
                state.setValue(Double.valueOf(String.valueOf(state.getValue())) - Double.valueOf(String.valueOf(rhs_value)));
        }
    }

    @Override
    public Action getCopy(){
        Action action =  new aAction(lhs, operator, rhs);
        action.action_id = action_id;
        return action;
    }
}
