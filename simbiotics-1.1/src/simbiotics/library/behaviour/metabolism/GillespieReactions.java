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
import simbiotics.plugs.base.Species;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.stochastic.Gillespie;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.utils.tools.Cloner;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 04/12/16
 */
public class GillespieReactions extends Behaviour {

    protected Gillespie gillespie;
    protected ArrayList<String> species = new ArrayList<>();
    protected ArrayList<Species> chemical_species = new ArrayList<>();
    public HashMap<String, ComplexReaction> reactions = new HashMap<>();
    protected HashMap<String, Double> species_quantities;
    protected HashMap<String, Double> new_species_quantities;
    protected double time_step;
    public boolean use_extracellular_chemicals = true;

    public GillespieReactions(){
        super("gillespie");
        time_step = Constants.get("TIME_STEP");
        setActive(true);
    }
    public iBehaviour getCopy(){
        GillespieReactions gillespie_reactions = new GillespieReactions();
        gillespie_reactions.use_extracellular_chemicals = use_extracellular_chemicals;

        if(chemical_species != null)
            for(Species chemical : chemical_species)
                gillespie_reactions.addSpecies(chemical.getStateId());

        if(species != null)
            for(String chemical : species)
                gillespie_reactions.addSpecies(chemical);

        if(reactions != null)
            for(Map.Entry<String, ComplexReaction> reaction : reactions.entrySet())
                gillespie_reactions.addReaction(reaction.getValue().getCopy());

        return Cloner.cloneBehaviour(gillespie_reactions, this);
    }

    public void run(){

        species_quantities = new HashMap<>();

        // store the original species populations
        for(String chemical : species)
            species_quantities.put(chemical, (double) agent.getState(chemical).getValue());

        // run gillespie, store results in a new array
        double time = World.getInstance().getWorldTime();
        double end_time = time + time_step;
        new_species_quantities = (HashMap<String, Double>)species_quantities.clone();
        gillespie.run(new_species_quantities, reactions, time, end_time);
    }

    public void apply(){
        for(String chemical : species)
            agent.getState(chemical).addData(new_species_quantities.get(chemical) - species_quantities.get(chemical));
    }

    public void addSpeciesIfNotThere(String id){
        if(species == null)
            species = new ArrayList<>();
        if(!species.contains(id))
            addSpecies(id);
    }
    public void addSpecies(String id){
        if(species == null)
            species = new ArrayList<>();
        species.add(id);
    }

    public void addReaction(ComplexReaction reaction){
        if(reactions == null)
            reactions = new HashMap<>();
        reactions.put(reaction.getId(), reaction);
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException {

    }

    public void setAgent(iAgent agent){
        super.setAgent(agent);
        gillespie = new Gillespie();
        addAllSpecies(World.getInstance().getChemicalSpecies());


        // add all the objects to the string of species
        for(Species a_species : chemical_species)
            addSpeciesIfNotThere(a_species.getStateId());


        // add all the species in reactions to the string of species
        for(Map.Entry<String, ComplexReaction> reaction : reactions.entrySet()){
            for(String reactant : reaction.getValue().getReactantList())
                addSpeciesIfNotThere(reactant);
            for(String product : reaction.getValue().getProductList())
                addSpeciesIfNotThere(product);
        }

        for(String chemical : species)
            if(agent.getState(chemical) == null)
                agent.getStates().add(new Species(chemical, use_extracellular_chemicals ? "chemical" : "state", 0));

    }

    public void addAllSpecies(ArrayList<String> chemical_species){
        for(String species_id : chemical_species){
            if(getAgent() != null)
                if(agent.getState(species_id) == null)
                    getAgent().getStates().add(new Species(species_id, use_extracellular_chemicals ? "chemical" : "state", 0));
            addSpeciesIfNotThere(species_id);
        }
    }

    public Gillespie getGillespie(){
        return gillespie;
    }
}
