package simbiotics.library.links.triggers.actions;

import simbiotics.core.engine.Library;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.library.links.triggers.base.TriggerManager;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Created by jonny on 30/01/18.
 */
public class aDelayedAction extends Action {

    public String the_actions = "";
    public double delay_time = 0.5;
    private double creation_time;
    private ArrayList<Action> action_objects;

    public aDelayedAction(){
        super("delayed_action");
    }

    public aDelayedAction(String the_actions, double delay_time){
        this();
        this.the_actions = the_actions;
        this.delay_time = delay_time;
    }

    @Override
    public void execute(){
        TriggerManager.schedule(action_objects, creation_time, delay_time);
    }

    public void init(){
        resolveActions();
    }


    public void resolveActions(){
        String[] action_array = the_actions.split(" AND ");

        System.err.println(Arrays.toString(action_array));
        for(int i = 0; i < action_array.length; i++){
            String single_condition = action_array[i];

            boolean resolved = false;
            for(String operator : Library.valid_relations){
                if(single_condition.contains(operator.replace(" ", ""))){
                    String[] condition_tokens = single_condition.split(operator);
                    String lhs = condition_tokens[0];
                    String rhs = condition_tokens[1];
                    addAction(new aAction(lhs, operator, rhs));
                    resolved = true;
                    break;
                }
            }

            if(!resolved){
                Action action = World.getInstance().getAction(single_condition);
                if(action == null)
                    continue;
                addAction(action.getCopy());
            }
        }
    }

    public void addAction(Action action){
        action.setAgent(agent);
        if(action_objects == null)
            action_objects = new ArrayList<>();
        action_objects.add(action);
    }

    public void setAgent(iAgent agent){
        super.setAgent(agent);
        creation_time = World.getInstance().getWorldTime();
    }
    @Override
    public Action getCopy(){
        Action action = new aDelayedAction(the_actions, delay_time);
        action.action_id = action_id;
        action.action_type = action_type;
        return action;
    }
}
