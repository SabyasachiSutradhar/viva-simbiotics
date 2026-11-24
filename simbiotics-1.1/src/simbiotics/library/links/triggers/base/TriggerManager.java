package simbiotics.library.links.triggers.base;

import cx3dp.utilities.HashT;
import simbiotics.core.engine.Library;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.structures.Pair;

import java.util.ArrayList;
import java.util.Map;

/**
 * Created by jonny on 31/01/18.
 */
public class TriggerManager {
    public static HashT<Action, Pair<Double, Double>> scheduled_actions = new HashT<>();

    static {

    }

    public static boolean isStaticProperty(String str){
        for(String static_prop : Library.static_properties)
            if(str.equals(static_prop)){
                if(str.equals("true") || str.equals("false"))
                    continue;
                return true;
            }
        return false;
    }

    public static boolean isBoolean(String str){
        return str.equals("true") || str.equals("false");
    }

    public static boolean isNumeric(String str){
        return str.matches("-?\\d+(\\.\\d+)?");  //match a number with optional '-' and decimal.
    }

    public static Object getPropertyFromAgent(String property, iAgent agent){
        property = property.replace(" ", "");
        if(property.equals("age"))
            return World.getInstance().getWorldTime() - agent.getCreationTime();
        else if(property.equals("time"))
            return World.getInstance().getWorldTime();
        else if(property.equals("world_time"))
            return World.getInstance().getWorldTime();
        else if(property.equals("interactions"))
            return agent.getBody().getPhysicalBonds().size();
        else if(property.equals("mass"))
            return agent.getBody().getMass();
        else if(property.equals("volume"))
            return agent.getBody().getVolume();
        else if(property.equals("pressure"))
            return agent.getBody().getPressure();
        else if(property.equals("neighbours"))
            return agent.getBody().getNeighboringPhysicalNodes().size();
        else if(property.equals("touched_surface"))
            return agent.getBody().getParentGeometry().getBoundaryData() != null;
        return null;
    }


    public static void schedule(ArrayList<Action> action_objects, double creation_time, double delay_time){
        if(action_objects != null)
            for(Action action : action_objects)
                scheduled_actions.put(action, new Pair(creation_time, delay_time));
    }

    public static void run(){
        if(scheduled_actions.size() == 0)
            return;
        ArrayList<Action> executed_list = new ArrayList<>();
        for(Map.Entry<Action, Pair<Double, Double>> scheduled_action : scheduled_actions.entrySet()){
            boolean executed = runSchedule(scheduled_action.getKey(), scheduled_action.getValue());
            if(executed)
                executed_list.add(scheduled_action.getKey());
        }

        for(Action action : executed_list)
            scheduled_actions.remove(action);
    }

    public static boolean runSchedule(Action action, Pair<Double, Double> details){
        return runSchedule(action, details.getKey(), details.getValue());
    }
    public static boolean runSchedule(Action action, Double creation_time, Double delay_time){
        if(World.getInstance().getWorldTime() > creation_time + delay_time){
            action.execute();
            return true;
        }
        return false;
    }
}
