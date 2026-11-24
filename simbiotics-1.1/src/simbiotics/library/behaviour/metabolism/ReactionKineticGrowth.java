/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.library.behaviour.metabolism;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.plugs.interfaces.iReaction;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 05/07/15.
 */
public class ReactionKineticGrowth extends Behaviour {
    public HashMap<String, KineticReaction> kinetic_reactions = new HashMap<>();
    public HashMap<String, Double> yields = new HashMap<>();
    protected double time_step;
    protected double delta_mass;

    /** Construcotrs and copy **/
    public ReactionKineticGrowth(){
        super("reaction_kinetic_growth");
        time_step = Constants.get("TIME_STEP");
    }
    public ReactionKineticGrowth(HashMap<String, KineticReaction> kinetic_reactions, HashMap<String, Double> yields){
        this();
        this.kinetic_reactions = kinetic_reactions;
        this.yields = yields;
    }
    public ReactionKineticGrowth getCopy(){
        ReactionKineticGrowth growth = new ReactionKineticGrowth();
        growth.inheritance_probability = inheritance_probability;
        growth.behaviour_id = behaviour_id;

        if(kinetic_reactions != null)
            for(Map.Entry<String, KineticReaction> reaction : kinetic_reactions.entrySet())
                growth.addReaction(reaction.getValue().getCopy());
        if(yields != null)
            for(Map.Entry<String, Double> yield : yields.entrySet())
                growth.addYield(yield.getKey(), yield.getValue());
        return growth;
    }

    /** Run this cell internal (store results for a synchronous update) **/
    public void run(){

        // initialise growth rate to be 0
        delta_mass = 0;

        // calculate the growth rate based on all of the reactions in this cell internal
        if(kinetic_reactions == null)
            return;

        for(KineticReaction reaction : kinetic_reactions.values()){

            // if the reaction is not active (turned off) then skip to next reaction
            if(!reaction.isActive())
                continue;

            // get the mass of the catalyst
            double catalyst_mass = agent.getBody().getMass();

            // get the growth rate for this reaction
            double growth_rate = reaction.calculateGrowthRate(agent);

            // if reaction is autocatalytic
            if(reaction.isAutocatalytic()){
                delta_mass += catalyst_mass * reaction.getCatalystYield() * Math.expm1(reaction.getCatalystYield() * growth_rate * time_step);
            }

            // if it is non-autocatalytic
            else{
                delta_mass += reaction.getYield() * catalyst_mass * growth_rate * time_step;
            }

        }
    }

    /** Update all of the cells synchronously **/
    public void apply(){
        agent.getBody().changeMassByAmount(delta_mass);
    }

    /** Divide the internal on mitosis **/
    public iBehaviour divide(double volume_ratio, double[] dir){
        return new ReactionKineticGrowth();
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    KineticReaction and yields         ////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void addYield(String substance_id, double yield){
        if(yields == null)
            yields = new HashMap<>();
        yields.put(substance_id, yield);
    }
    public double getYield(String substance_id){
        return yields.get(substance_id);
    }
    public void addReaction(KineticReaction reaction){
        if(kinetic_reactions == null)
            kinetic_reactions = new HashMap<>();
        kinetic_reactions.put(reaction.getId(), reaction);
    }
    public iReaction getReaction(String reaction_id){
        return kinetic_reactions.get(reaction_id);
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void serialize(DataOutputStream os) throws IOException{

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{

    }
}
