package simbiotics.library.models.autocatalytic_sets;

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
public class ReactionReporter extends Behaviour {

    HashMap<String, Double> reaction_intensity = new HashMap<>();
    public String state;

    @Override
    public iBehaviour getCopy(){
        ReactionReporter colourer = new ReactionReporter();

        for(Map.Entry<String, Double> reaction : reaction_intensity.entrySet())
            colourer.addReaction(reaction.getKey());

        return colourer;
    }

    @Override
    public void run(){
        Gillespie gillespie = getAgent().<GillespieReactions>getCellModuleCasted("reactions").getGillespie();

        if(gillespie.getReactionsOccured() != null)
            for(String reaction_id : gillespie.getReactionsOccured())
                increaseReactionIntensity(reaction_id);

        for(String reaction_id : reaction_intensity.keySet())
            decreaseReactionIntensity(reaction_id);
    }

    public void increaseReactionIntensity(String reaction_id){
        reaction_intensity.put(reaction_id, reaction_intensity.get(reaction_id) + 10);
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
        double purple = (reaction_intensity.get("reaction_3_catalysed") + reaction_intensity.get("reaction_3"));
        double yellow = (reaction_intensity.get("reaction_8_catalysed") + reaction_intensity.get("reaction_8"));
        double red = (reaction_intensity.get("reaction_3_catalysed") + reaction_intensity.get("reaction_3") + reaction_intensity.get("reaction_6_catalysed") + reaction_intensity.get("reaction_6") + reaction_intensity.get("reaction_7_catalysed") + reaction_intensity.get("reaction_7")) / 3;
        double blue = (reaction_intensity.get("reaction_4_catalysed") + reaction_intensity.get("reaction_4") + reaction_intensity.get("reaction_2_catalysed") + reaction_intensity.get("reaction_2") + reaction_intensity.get("reaction_1_catalysed") + reaction_intensity.get("reaction_1")) / 3;
        double green = (reaction_intensity.get("reaction_5_catalysed") + reaction_intensity.get("reaction_5"));

        if(isMax(purple, yellow, red, blue, green)){
            agent.setColor(new Color(150, 0, 150, 255));
            state = "purple";
        }else if(isMax(yellow, purple, red, blue, green)){
            agent.setColor(Color.YELLOW);
            state = "yellow";
        }else if(isMax(red, yellow, purple, blue, green)){
            agent.setColor(Color.RED);
            state = "red";
        }else if(isMax(blue, yellow, red, purple, green)){
            agent.setColor(Color.BLUE);
            state = "blue";
        }else if(isMax(green, yellow, red, blue, purple)){
            agent.setColor(Color.GREEN);
            state = "green";
        }else{
            agent.setColor(Color.WHITE);
            state = "white";
        }
    }

    public boolean isMax(double value, double... others){
        for(double other : others)
            if(value < other)
                return false;
        return true;
    }

}
