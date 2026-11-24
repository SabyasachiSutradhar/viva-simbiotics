package simbiotics.library.links.triggers.actions;

import simbiotics.library.agents.Cell;
import simbiotics.library.links.triggers.base.Action;

/**
 * Created by jonny on 30/01/18.
 */
public class aDivide extends Action {

    public double ratio = 0.5;

    public aDivide(){
        super("divide");
    }

    public aDivide(double ratio){
        this();
        this.ratio = ratio;
    }

    @Override
    public void execute(){
        ((Cell)agent).divide(ratio);
    }

    @Override
    public Action getCopy(){
        Action action = new aDivide(ratio);
        action.action_id = action_id;
        return action;
    }
}
