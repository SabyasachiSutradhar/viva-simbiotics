package simbiotics.library.behaviour.general;

import simbiotics.core.engine.Library;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.links.triggers.actions.aAction;
import simbiotics.library.links.triggers.base.Action;
import simbiotics.utils.resolvers.MechanismResolver;
import simbiotics.plugs.interfaces.iHaveMechanism;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 26/06/17.
 */
public class PeriodicAction extends Behaviour implements iHaveMechanism {

    protected ArrayList<Action> actions_list = null;

    public String actions = "";

    public double period = 1.0;
    private double last_run = 0;

    public PeriodicAction(){
        super("periodic_action");
        MechanismResolver.add(this);
    }
    public PeriodicAction(String trigger_id){
        this();
        this.behaviour_id = trigger_id;
    }
    public PeriodicAction getCopy(){
        PeriodicAction trigger = new PeriodicAction();
        trigger.actions = actions;
        trigger.inheritance_probability = inheritance_probability;
        trigger.behaviour_id = behaviour_id;
        trigger.period = period;

        if(actions_list != null)
            for(Action action : actions_list)
                trigger.addAction(action.getCopy());

        return trigger;
    }

    public void run(){

        double time = World.getInstance().getWorldTime();
        if(time < last_run + period)
            return;

        last_run = time;

        if(actions_list != null)
            for(Action action : actions_list)
                action.execute();

    }

    public void apply(){

    }

    @Override
    public void resolveMechanism(){
        resolveActions();
    }

    public void resolveActions(){
        String[] action_array = actions.split(" AND ");

        for(int i = 0; i < action_array.length; i++){
            String single_action = action_array[i];

            boolean resolved = false;
            for(String operator : Library.valid_relations){
                // FOR VALUE SETTING
                if(single_action.contains(operator.replace(" ", ""))){
                    String[] action_tokens = single_action.split(operator);
                    String lhs = action_tokens[0];
                    String rhs = action_tokens[1];
                    addAction(new aAction(lhs, operator, rhs));
                    resolved = true;
                    break;
                    // FOR FUNCTION CALLS
                }
            }

            if(!resolved){
                Action action = World.getInstance().getAction(single_action);
                if(action == null)
                    continue;
                addAction(action.getCopy());
            }
        }
    }


    public void setAgent(iAgent agent){
        super.setAgent(agent);

        if(actions_list != null)
            for(Action action : actions_list){
                action.setAgent(agent);
                action.init();
            }
    }

    public void addAction(Action action){
        if(actions_list == null)
            actions_list = new ArrayList<>();
        actions_list.add(action);
        action.setAgent(agent);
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
