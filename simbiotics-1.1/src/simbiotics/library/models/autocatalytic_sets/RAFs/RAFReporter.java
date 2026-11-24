package simbiotics.library.models.autocatalytic_sets.RAFs;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.utils.maths.stochastic.Gillespie;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Created by jonny on 15/06/17.
 */
public class RAFReporter extends Behaviour {

    HashMap<String, Double> reaction_intensity = new HashMap<>();
    public String state = "BLACK";
    public double threshold;

    public RAFReporter(){
        super("raf_reporter");
    }
    public RAFReporter(double threshold){
        this();
        this.threshold = threshold;
    }

    @Override
    public iBehaviour getCopy(){
        RAFReporter colourer = new RAFReporter(threshold);
        colourer.behaviour_id = behaviour_id;
        colourer.inheritance_probability = inheritance_probability;

        for(Map.Entry<String, Double> reaction : reaction_intensity.entrySet())
            colourer.addReaction(reaction.getKey());

        return colourer;
    }

    @Override
    public void run(){
        Gillespie gillespie = getAgent().<GillespieReactions>getCellModuleCasted("gillespie").getGillespie();

        if(gillespie.getReactionsOccured() != null)
            for(String reaction_id : gillespie.getReactionsOccured())
                increaseReactionIntensity(reaction_id);

        for(String reaction_id : reaction_intensity.keySet())
            decreaseReactionIntensity(reaction_id);
    }

    public void increaseReactionIntensity(String reaction_id){
        double previous = 0;
        if(reaction_intensity.get(reaction_id) != null)
            previous = reaction_intensity.get(reaction_id);
        reaction_intensity.put(reaction_id, previous + 10);
    }

    public void decreaseReactionIntensity(String reaction_id){
        double value = reaction_intensity.get(reaction_id) - 1;
        reaction_intensity.put(reaction_id, value > 0 ? value : 0);
    }

    public void addReactions(Set<String> reactions){
        for(String reaction : reactions)
            addReaction(reaction);
    }

    public void addReactions(ArrayList<String> reactions){
        for(String reaction : reactions)
            addReaction(reaction);
    }

    public void addReaction(String reaction){
        reaction_intensity.put(reaction, 0.0);
    }

    @Override
    public void apply(){
        double _110 = agent.getGeometry().getIntracellularQuantity("110");
        double _00100 = agent.getGeometry().getIntracellularQuantity("00100");
        double _11100 = agent.getGeometry().getIntracellularQuantity("11100");
        double _01111 = agent.getGeometry().getIntracellularQuantity("01111");

        if(_110 < threshold){
            agent.setColor(new Color(0, 0, 0, 255));
            state = "BLACK";
        }
        else if(_00100 < threshold && _11100 < threshold && _01111 < threshold){
            agent.setColor(new Color(255, 255, 0, 255));
            state = "YELLOW";
        }
        else if(_00100 >= threshold && _11100 < threshold && _01111 < threshold){
            agent.setColor(new Color(255, 0, 0, 255));
            state = "RED";
        }
        else if(_00100 < threshold && _11100 >= threshold && _01111 < threshold){
            agent.setColor(new Color(0, 0, 255, 255));
            state = "BLUE";
        }
        else if(_00100 < threshold && _11100 >= threshold && _01111 >= threshold){
            agent.setColor(new Color(0, 255, 0, 255));
            state = "GREEN";
        }
        else if(_00100 >= threshold && _11100 >= threshold && _01111 < threshold){
            agent.setColor(new Color(136, 70, 200, 255));
            state = "PURPLE";
        }
        else if(_00100 >= threshold && _11100 >= threshold && _01111 >= threshold){
            agent.setColor(new Color(255, 255, 255, 255));
            state = "WHITE";
        }
    }

    public boolean isMax(double value, double... others){
        for(double other : others)
            if(value < other)
                return false;
        return true;
    }

}
