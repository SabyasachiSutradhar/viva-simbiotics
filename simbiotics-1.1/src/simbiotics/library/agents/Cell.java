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

package simbiotics.library.agents;

import simbiotics.plugs.base.Agent;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Library;
import simbiotics.plugs.interfaces.iBody;
import simbiotics.plugs.base.Links;
import simbiotics.plugs.base.State;
import simbiotics.plugs.base.States;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iState;
import simbiotics.core.model.World;
import simbiotics.plugs.interfaces.iLink;
import simbiotics.core.engine.Constants;
import cx3dp.utilities.HashT;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Cell, the representation of a cellular entity.
 *
 * @author Jonathan Naylor
 */
public class Cell extends Agent {


    // cell type (species)
    protected String cell_type;
    public boolean ran = false;

    HashMap<String, Double> species_quantity = new HashT<>();

    /**
     * Cell Constructor(s)
     **/
    public Cell(){
        super(World.getInstance().getAgentCounter().incrementAndGet(), "cell");
        this.the_behaviours = new HashT<>();
    }

    public Cell(String cell_type){
        this();
        setCellType(cell_type);
    }

    public Cell getCopy(){
        Cell new_cell = new Cell(cell_type);
        for(Map.Entry<String, iBehaviour> module : the_behaviours.entrySet())
            new_cell.installCellBehaviour(module.getKey(), module.getValue().getCopy());
        return new_cell;
    }

    /**
     * Run the cell at each iteration (only calculate updates, for all cells to be updated synchronously in Cell.apply())
     **/
    public void run(){
        if(the_states != null)
            syncChemicalsAndStates();
        // run all of the behaviour modules
        synchronized(the_behaviours){
            for(iBehaviour m : the_behaviours.values())
                m.execute();
        }

        ran = true;

    }

    /**
     * Update the cells synchronously
     **/
    public void apply(){
        if(!ran)
            return;

        ran = false;

        body.apply();

        // apply the biology (update behaviour modules)
        for(iBehaviour m : the_behaviours.values())
            m.apply();

        // update the cell states
        if(the_states != null)
            the_states.update();

        // update the cell links
        if(the_links != null)
            the_links.apply();

        if(the_states == null)
            return;

        updateChemicalsAndStates();
    }

    public void syncChemicalsAndStates(){
        if(the_states == null)
            return;

        for(iState state : getStates().getStates()){

            // if it's a chemical species, ensure it is synchronised with the intracellular quantity
            if(state.getStateType().equals("chemical")){
                Chemical intracellular = getBody().getIntracellularChemicals().get(state.getStateId());
                if(intracellular == null)
                    getBody().addIntracellularChemical(intracellular = new Chemical(state.getStateId()));
                else
                    intracellular.applyCalculations();
                double amount = intracellular.getQuantity();
                state.setValue(amount);
                state.update();
                species_quantity.put(state.getStateId(), amount);
            }

            if(state.getStateType().equals("mass"))
                state.setValue(getBody().getMass());
        }
    }

    public void updateChemicalsAndStates(){
        for(iState state : getStates().getStates()){

            // if the chemical species, make sure to add the difference (y[i] - state.getData() [this is equal to new value - old value])
            // then add this difference (which is the amount which has been produced or consumed in the solver) to the intracellular quantity
            if(state.getStateType().equals("chemical")){
                state.update();
                double difference = (double) state.getValue() - species_quantity.get(state.getStateId());
                Chemical intracellular_chemical = getBody().getIntracellularChemicals().get(state.getStateId());
                intracellular_chemical.addQuantity(difference);
                intracellular_chemical.applyCalculations();
                state.setValue(getBody().getIntracellularChemicals().get(state.getStateId()).getQuantity());
                state.update();
            }
            if(state.getStateType().equals("mass")){
                getBody().setMass((double) state.getValue());
            }
        }
    }


    ////////////////////////////////////////////////////////////////////////////
    /////////			   Utility								////////////////
    ////////////////////////////////////////////////////////////////////////////

    /**
     * Get a cells active biomass radius
     **/
    public double getRadiusOfActiveBiomass(){
        return Math.pow(getVolumeOfActiveBiomass() / (4.0 / 3.0) / Math.PI, 1.0 / 3.0);
    }

    /**
     * Get a cells active biomass radius
     **/
    public double getVolumeOfActiveBiomass(){

        // get the volume of the entire cell (active and inert biomass)
        double volume_total_biomass = body.getVolume();

        // initialise the volume of the active biomass to be the total volume
        double volume_active_biomass = volume_total_biomass;

        // for each volumen of inert biomass, deduct its volume from the total volume
        for(iBehaviour behaviour : the_behaviours.values()){

            if(!behaviour.hasVolume())
                continue;

            // get the volume of the inert biomass
            double volume_inert_biomass = behaviour.getVolume();

            // deduct the inert biomass volume from the total volume
            volume_active_biomass -= volume_inert_biomass;
        }

        return volume_active_biomass;
    }

    /**
     * Kill this cell
     **/
    public void kill(){
        for(Map.Entry<String, Chemical> chemical_entry : getBody().getIntracellularChemicals().entrySet()){
            Chemical chemical = chemical_entry.getValue();
            if(!chemical.isDiffusable())
                continue;
            getBody().getExtracellularChemicals().get(chemical.getChemicalId()).addQuantity(chemical.getFutureQuantity());
            chemical.setQuantity(0);
            chemical.applyCalculations();
        }
        World.getInstance().removeCell(this);
    }


    ////////////////////////////////////////////////////////////////////////////
    /////////			Cell division (mitosis)					////////////////
    ////////////////////////////////////////////////////////////////////////////

    /**
     * Divide the cell for mitosis
     **/
    public iAgent divide(){
        return divide((0.5 - Constants.get("DIVISION_OFFSET")) + (Constants.get("DIVISION_OFFSET") * 2 * World.getInstance().getRandomDouble()));
    }

    /**
     * Divide the cell with a given volume ratio and direction of division
     **/
    public Cell divide(double volume_ratio){

        // create a daughter cell.
        Cell new_cell = new Cell();

        new_cell.setCellType(getAgentType());
        new_cell.setType(getType());
        new_cell.species_quantity = new HashMap<String, Double>();

        syncChemicalsAndStates();

        // check to see if there is room to create the geometry - if so, create it
        iBody new_body = body.divide(volume_ratio);
        if(new_body == null)
            return null;

        // install the geometry
        new_cell.installBody(new_body, false);

        // install the cell states
        if(the_states != null)
            new_cell.installStates(the_states.getCopy());

        new_body.installLocally();

        // install the CellModules that have to be copied
        for(Map.Entry<String, iBehaviour> entry : the_behaviours.entrySet()){
            iBehaviour module = entry.getValue();
            double inheritance_probability = module.getInheritanceProbability();
            if(inheritance_probability == 0){
                continue;
            }else if(inheritance_probability == 1){
                new_cell.installCellBehaviour(entry.getKey(), module.divide(volume_ratio));
            }else{
                if(inheritance_probability >= World.getRandomDouble())
                    new_cell.installCellBehaviour(entry.getKey(), module.divide(volume_ratio));
            }

        }

        // install the cell links
        if(the_links != null)
            new_cell.installLinks(the_links.getCopy());


        //for(Map.Entry<String, Double> species : species_quantity.entrySet()){
        for(Map.Entry<String, Chemical> chemical : getBody().getIntracellularChemicals().entrySet()){
            double original_value = chemical.getValue().getQuantity();
            getBody().getIntracellularChemicals().get(chemical.getKey()).setQuantity(original_value * volume_ratio);
            getBody().getIntracellularChemicals().get(chemical.getKey()).applyCalculations();
            if(!new_body.getIntracellularChemicals().containsKey(chemical.getKey()))
                new_body.addIntracellularChemical(new Chemical(chemical.getKey()));
            new_body.getIntracellularChemicals().get(chemical.getKey()).setQuantity(original_value * (1 - volume_ratio));
            new_body.getIntracellularChemicals().get(chemical.getKey()).applyCalculations();
        }

        syncChemicalsAndStates();
        new_cell.syncChemicalsAndStates();
        World.getInstance().addCell(new_cell);

        return new_cell;
    }


    ////////////////////////////////////////////////////////////////////////////
    /////////				Links								////////////////
    ////////////////////////////////////////////////////////////////////////////

    /**
     * Install a list of states
     **/
    public void installLinks(Links links){
        this.the_links = links;
        this.the_links.install(this);
    }

    /**
     * Get states as list
     **/
    public Links getLinks(){
        return the_links;
    }


    ////////////////////////////////////////////////////////////////////////////
    /////////			Getters n setters						////////////////
    ////////////////////////////////////////////////////////////////////////////

    /**
     * Set the cell's birth diameter
     **/
    public void setBirthDiameter(double diameter){
        if(body != null) body.setBirthDiameter(diameter);
    }

    /**
     * Set the cell type (different to Agent type)
     **/
    public void setCellType(String cell_type){
        this.cell_type = cell_type;
    }

    /**
     * Get the cell type
     **/
    public String getAgentType(){
        return cell_type;
    }


    ////////////////////////////////////////////////////////////////////////////
    /////////			Serialization/deserialization			////////////////
    ////////////////////////////////////////////////////////////////////////////


    /**
     * Deserealizing a cell when loading the state
     **/
    public void deserialize(DataInputStream is) throws IOException{

        // deserialize Agent
        super.deserialize(is);

        // deserialize this Cell
        cell_type = is.readUTF();

        // deserialize Modules
        boolean has_modules = is.readBoolean();
        if(has_modules){
            int module_list_size = is.readInt();
            for(int i = 0; i < module_list_size; i++){
                String module_id = is.readUTF();
                String module_type = is.readUTF();
                boolean active = is.readBoolean();

                iBehaviour module = Library.getModule(module_type).getCopy();
                module.setActive(active);
                module.setBehaviourType(module_type);
                module.deserialize(is);
                installCellBehaviour(module_id, module);
            }
        }

        // deserialize States
        boolean has_states = is.readBoolean();
        if(has_states){
            int states_list_size = is.readInt();
            States states = new States();
            String states_id = is.readUTF();
            states.setStatesId(states_id);

            for(int i = 0; i < states_list_size; i++){
                String state_id = is.readUTF();
                boolean active = is.readBoolean();

                iState state = new State(state_id);
                state.deserialize(is);
                state.setActive(active);
                states.add(state);

                boolean has_data = is.readBoolean();
                /*if(has_data){
														FIX THIS !!!!!!!!!!!!!!!!!
				}*/
            }
            installStates(states);
        }

        // deserialize Links
        boolean has_links = is.readBoolean();
        if(has_links){
            int links_list_size = is.readInt();
            Links links = new Links();
            String links_id = is.readUTF();
            links.setLinksId(links_id);
            for(int i = 0; i < links_list_size; i++){
                String link_id = is.readUTF();
                iLink link = Library.getLink(link_id).getCopy();
                link.deserialize(is);
                links.add(link);
            }
            installLinks(links);
        }
    }

    /**
     * Serialize the Cell for saving the state
     **/
    public void serialize(DataOutputStream os) throws IOException{

        // serialize Agent
        super.serialize(os);

        // serialize this Cell
        os.writeUTF(cell_type);

        // serialize Modules
        boolean has_modules = the_behaviours.values() != null;
        Collection<iBehaviour> module_list = the_behaviours.values();
        os.writeBoolean(has_modules);
        if(has_modules){
            os.writeInt(module_list.size());
            for(iBehaviour module : module_list){
                os.writeUTF(module.getBehaviourId());
                os.writeUTF(module.getBehaviourType());
                os.writeBoolean(module.isActive());
                module.serialize(os);
            }
        }

        // write a flag whether the cell has states - if so, serialize them
        boolean has_states = the_states != null;
        os.writeBoolean(has_states);
        if(has_states){
            os.writeInt(the_states.getStates().size());
            os.writeUTF(the_states.getStatesId());
            for(iState state : the_states.getStates()){
                os.writeUTF(state.getStateId());
                os.writeBoolean(state.isActive());
                os.writeBoolean(state.hasData());
                //		if(state.hasData())
                //			state.getData().serialize(os);				FIX THIS!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
            }
        }

        // write a flag whether the cell has an links - if so, serialize them
        boolean has_links = the_links != null;
        os.writeBoolean(has_links);
        if(has_links){
            os.writeInt(the_links.getLinks().size());
            os.writeUTF(the_links.getLinksId());
            for(iLink link : the_links.getLinks()){
                os.writeUTF(link.getLinkId());
                link.serialize(os);
            }
        }
    }
}