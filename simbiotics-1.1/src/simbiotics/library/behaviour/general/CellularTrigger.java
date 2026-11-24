package simbiotics.library.behaviour.general;

import simbiotics.core.engine.Library;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.links.triggers.actions.aAction;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.library.links.triggers.base.Condition;
import simbiotics.library.links.triggers.conditions.cCondition;
import simbiotics.utils.resolvers.MechanismResolver;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.interfaces.iHaveMechanism;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 26/06/17.
 */
public class CellularTrigger extends Behaviour implements iHaveMechanism {

    protected ArrayList<Pair<String, Condition>> conditions_list = null;
    protected ArrayList<Action> actions_list = null;

    public String conditions = "";
    public String actions = "";
    public boolean one_shot = true;
    protected boolean fired = false;

    public CellularTrigger(){
        super("trigger");
        MechanismResolver.add(this);
    }
    public CellularTrigger(String trigger_id){
        this();
        this.behaviour_id = trigger_id;
    }
    public CellularTrigger getCopy(){
        CellularTrigger trigger = new CellularTrigger();
        trigger.conditions = conditions;
        trigger.actions = actions;
        trigger.inheritance_probability = inheritance_probability;
        trigger.behaviour_id = behaviour_id;
        trigger.one_shot = one_shot;
        trigger.active = active;

        if(conditions_list != null)
            for(Pair<String, Condition> condition : conditions_list)
                trigger.addCondition(condition.getKey(), condition.getValue().getCopy());
        if(actions_list != null)
            for(Action action : actions_list)
                trigger.addAction(action.getCopy());

        return trigger;
    }

    public void run(){
        if(one_shot && fired)
            return;

        if(!evaluateConditions())
            return;

        fired = true;

        if(actions_list != null)
            for(Action action : actions_list)
                action.execute();

    }

    public void apply(){

    }

    @Override
    public void resolveMechanism(){
        resolveConditions();
        resolveActions();

    }

    public void resolveConditions(){
        String[] condition_array = conditions.split(" AND ");

        for(int i = 0; i < condition_array.length; i++){
            String single_condition = condition_array[i];

            boolean resolved = false;

            for(String operator : Library.valid_relations){
                if(single_condition.contains(operator.replace(" ", ""))){
                    String[] condition_tokens = single_condition.split(operator);
                    String lhs = condition_tokens[0];
                    String rhs = condition_tokens[1];
                    addCondition(new cCondition(lhs, operator, rhs));
                    resolved = true;
                    break;
                }
            }
            if(!resolved){
                Condition condition = World.getInstance().getCondition(single_condition);
                if(condition == null)
                    continue;
                addCondition(condition.getCopy());
            }
        }

    }

    public void resolveActions(){
        String[] action_array = actions.split(" AND ");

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

    public void addCondition(Condition condition){
        addCondition("AND", condition);
    }

    public void addCondition(String relation, Condition condition){
        if(conditions_list == null)
            conditions_list = new ArrayList<>();
        conditions_list.add(new Pair(relation, condition));
    }

    public void setAgent(iAgent agent){
        super.setAgent(agent);
        if(conditions_list != null)
            for(Pair<String, Condition> condition : conditions_list)
                condition.getValue().setAgent(agent);
        if(actions_list != null)
            for(Action action : actions_list){
                action.setAgent(agent);
                action.init();
            }
    }

    public void removeCondition(Condition condition){
        conditions_list.remove(condition);
    }

    public void addAction(Action action){
        if(actions_list == null)
            actions_list = new ArrayList<>();
        actions_list.add(action);
    }

    public boolean evaluateConditions(){
        boolean result = true;

        if(conditions_list == null)
            return true;

        if(conditions_list.size() == 1)
            return conditions_list.get(0).getValue().isTrue();

        for(int i = 0; i < conditions_list.size()-1; i++){
            Condition condition1 = conditions_list.get(i).getValue();
            Condition condition2 = conditions_list.get(i+1).getValue();
            String relation = conditions_list.get(i+1).getKey();


            result &= evaluateConditionPair(condition1, relation, condition2);
        }
        return result;
    }

    public boolean evaluateConditionPair(Condition condition1, String relation, Condition condition2){
        if(relation.equals("AND"))
            return condition1.isTrue() && condition2.isTrue();
        else
            return condition1.isTrue() || condition2.isTrue();
    }




    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

    }

}
