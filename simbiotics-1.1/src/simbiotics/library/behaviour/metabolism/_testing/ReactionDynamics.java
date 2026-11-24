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

package simbiotics.library.behaviour.metabolism._testing;

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.Behaviour;
import simbiotics.library.behaviour.metabolism.reaction.BasicReaction;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 05/07/15.
 */
public class ReactionDynamics extends Behaviour {
    private ArrayList<BasicReaction> reactions;

    /** Construcotrs and copy **/
    public ReactionDynamics(){
        reactions = new ArrayList<>();
        setBehaviourType("reaction_dynamics");
    }
    public ReactionDynamics getCopy(){
        ReactionDynamics new_internal = new ReactionDynamics();
        for(BasicReaction reaction : reactions)
            new_internal.addReaction(reaction.getCopy());
        return new_internal;
    }

    /** Run this cell internal (store results for a synchronous update) **/
    public void run(){
        for(BasicReaction reaction : reactions)
            runReaction(reaction);
    }

    /** Run the given reaction **/
    public void runReaction(BasicReaction reaction){

        // initialise the list to store reactant concentrations
        double[] reactants = new double[reaction.getReactants().length];

        // get all reactant concentrations
        for(int i = 0; i < reactants.length; i++){
            reactants[i] = agent.getBody().getExtracellularConcentration(reaction.getReactants()[i]);
        }

        double flux = (reaction.getForwardRate() - reaction.getBackwardRate()) * Constants.get("TIME_STEP");

        // initialise the list to store products concentrations
        Chemical[] products = new Chemical[reaction.getProducts().length];

        // get all reactant concentrations
        for(int i = 0; i < reactants.length; i++){
            products[i] = agent.getBody().getExtracellularChemicals().get(reaction.getReactants()[i]);
            products[i].addQuantity(flux);
        }
    }

    /** Update all of the cells synchronously **/
    public void apply(){

    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    KineticReaction and yields         /////////////
    ////////////////////////////////////////////////////////////////////////

    public void addReaction(BasicReaction reaction){
        reactions.add(reaction);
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
