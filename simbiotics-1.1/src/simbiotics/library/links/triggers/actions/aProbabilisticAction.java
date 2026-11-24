package simbiotics.library.links.triggers.actions;

import simbiotics.core.engine.Library;
import simbiotics.core.model.World;
import simbiotics.library.links.triggers.base.Action;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Created by jonny on 30/01/18.
 */
public class aProbabilisticAction extends Action {

    public String the_actions = "";
    public double probability = 0.5;
    private ArrayList<Action> action_objects = null;

    public aProbabilisticAction(){
        super("probabilistic_action");
    }

    public aProbabilisticAction(String the_actions){
        this();
        this.the_actions = the_actions;
    }
    public aProbabilisticAction(String the_actions, double probability){
        this();
        this.the_actions = the_actions;
        this.probability = probability;
    }

    @Override
    public void execute(){
        if(World.getRandomDouble() < probability)
            if(action_objects != null)
                for(Action action : action_objects)
                    action.execute();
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

    @Override
    public Action getCopy(){
        Action action = new aProbabilisticAction(the_actions, probability);
        action.action_id = action_id;
        action.action_type = action_type;
        return action;
    }
}
