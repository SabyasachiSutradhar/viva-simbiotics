package simbiotics.library.links.triggers.actions;

import simbiotics.plugs.interfaces.iState;
import simbiotics.library.links.triggers.base.Action;

/**
 * Created by jonny on 30/01/18.
 */
public class aChangeStateValue extends Action {

    public String state_id = "";
    public Object value = "";

    public aChangeStateValue(){
        super("change_state");
    }

    public aChangeStateValue(String state_id, Object value){
        this();
        this.state_id = state_id.replace(" ", "");
        this.value = value;
    }

    @Override
    public void execute(){
        iState state = agent.getState(state_id);
        if(state == null)
            return;
        if(value.equals("true") || value.equals("false"))
            state.setActive(Boolean.parseBoolean(String.valueOf(value)));
        else
            state.setValue(value);
    }

    @Override
    public Action getCopy(){
        Action action = new aChangeStateValue(state_id, value);
        action.action_id = action_id;
        return action;
    }
}
