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

package simbiotics.plugs.base;

import cx3dp.utilities.HashT;
import simbiotics.core.model.World;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iBody;
import simbiotics.plugs.interfaces.iState;
import cx3dp.utilities.serialisation.CustomSerializable;

import java.awt.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;

/**
 * Created by jonny
 *
 * Agent class represents an individual in the model.
 * Each agent has an associated Integer id, which makes it uniquely identifiable, and a String type, which describes the agent type (cell, eps, etc...)
 * Additionally each agent has an associated geometry, set of states and links.
 *
 */
public abstract class Agent implements iAgent, Serializable, CustomSerializable {

	protected int id;
	protected String type;
	public iBody body;
	public States the_states;
	public Links the_links;
	public HashT<String, iBehaviour> the_behaviours;
	public double creation_time;


	////////////////////////////////////////////////////////////////////////
	////////////////	   Constructors n' copy        	////////////////////
	////////////////////////////////////////////////////////////////////////

	public Agent(int id, String type){
		this.id = id;
		this.type = type;
		this.the_states = null;
		this.the_links = null;
		this.creation_time = World.getInstance().getWorldTime();
	}
	public abstract Agent getCopy();



	////////////////////////////////////////////////////////////////////////
	////////////////	   Abstract methods         	////////////////////
	////////////////////////////////////////////////////////////////////////

	public abstract void run();
	public abstract void apply();
	public abstract void kill();



	////////////////////////////////////////////////////////////////////////
	////////////////	       Geometry         		////////////////////
	////////////////////////////////////////////////////////////////////////

	/** Install a geometry to this cell **/
	public void installBody(iBody new_body){
		installBody(new_body, true);
	}
	public void installBody(Geometry new_geometry){
		installBody(new_geometry, true);
	}
	public void installBody(Geometry new_geometry, boolean install_locally){
		//body.addGeometry(new_geometry, install_locally);
	}
	public void installBody(iBody new_body, boolean install_locally){

		// Remove any currently installed geometry from the simulation
		if(body != null)
			body.uninstall();

		// Set the old geometry and install it
		body = new_body;
		body.setAgent(this);
	}

	/** Get the physical local of the cell **/
	public double[] getPosition() {
		return body.getMassLocation();
	}

	/** Get the Geometry **/
	public iBody getBody(){
		return body;
	}
	public Geometry getGeometry(){
		return body.getParentGeometry();
	}
	public ArrayList<Geometry> getFullBody(){
		return body.getFullBody();
	}

	@Override
	public String getAgentType(){
		return "NULL";

	}

	/** Recursively get all of the geometries related to a single agent - checked array contains ID's of geometries which have been checked **/
	public ArrayList<Geometry> getFullStructure(){
		return body.getFullStructure();
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	    	States         			////////////////////
	////////////////////////////////////////////////////////////////////////

	public void addStateIfNotThere(ArrayList<iState> states){
		for(iState state : states){
			if(this.the_states == null)
				this.the_states = new States();

			if(!this.the_states.hasState(state.getStateId()))
				installState(state.getStateId(), state);

			if(state.getStateType().equals("chemical")){
				if(!getGeometry().getIntracellularChemicals().containsKey(state.getStateId()))
					getGeometry().addIntracellularChemical(World.getInstance().getChemicalMap().get(state.getStateId()).getCopy());
				else
					state.setValue(getGeometry().getIntracellularChemicals().get(state.getStateId()).getFutureQuantity());
			}
		}
	}
	public void addStateIfNotThere(ArrayList<iState> states, String state_type){
		for(iState state : states){
			if(this.the_states == null)
				this.the_states = new States();

			if(state.getStateId().equals("mass")){
				state.setStateType("mass");
				state.setValue(getBody().getMass());
				state.update();
			}

			if(!state.getStateType().equals("mass"))
				state.setStateType(state_type);

			if(!this.the_states.hasState(state.getStateId()))
				installState(state.getStateId(), state);

			if(state.getStateType().equals("chemical")){
				if(!getGeometry().getIntracellularChemicals().containsKey(state.getStateId())){
					Chemical chemical = World.getInstance().getChemicalMap().get(state.getStateId());
					if(chemical == null)
						World.getInstance().installChemicalSpecies(chemical = new Chemical(state.getStateId()));
					getGeometry().addIntracellularChemical(chemical.getCopy());
				}
				state.setValue(getGeometry().getIntracellularChemicals().get(state.getStateId()).getFutureQuantity());
				state.update();
			}

		}
	}

	/** Install a state **/
	public void installState(String state_id, iState state){
		if(the_states == null)
			the_states = new States();
		the_states.add(state_id, state);
	}

	/** Install a list of states **/
	public void installStates(States states){
		this.the_states = states;

		for(iState state : states.getStates()){
			if(state.getStateType().equals("chemical")){
				Chemical chemical = World.getInstance().getChemicalMap().get(state.getStateId()).getCopy();
				chemical.setQuantity((double)state.getValue());
				chemical.applyCalculations();
				getBody().addIntracellularChemical(chemical);
			}

			if(state.getStateType().equals("mass")){
				state.setValue(getBody().getMass());
				state.update();
			}
		}
	}

	/** Remove state **/
	public void removeState(String state_id){
		the_states.removeState(state_id);
	}

	/** Get a state **/
	public iState getState(String state_id) throws NullPointerException {
		if(the_states == null)
			return null;
		return the_states.getState(state_id);
	}

	/** Get a state with its type casted **/
	public <T> T getStateType(String state_id) throws ClassCastException, NullPointerException  {
		return (T) the_states.getState(state_id);
	}


	/** Get states as list **/
	public States getStates(){
		if(the_states == null)
			return the_states = new States();
		return the_states;
	}

	/** Get states as list **/
	public Collection<iState> getStatesList(){
		return the_states.getStates();
	}

	/** Check if a state exists **/
	public boolean hasState(String state_id){
		if(the_states == null)
			return false;
		return the_states.hasState(state_id);
	}

	/** Install a cell module - store the module and associated it with this cell and id **/
	public void installCellBehaviour(String module_id, iBehaviour module){
		module.setBehaviourId(module_id);
		module.setAgent(this);
		synchronized(the_behaviours){
			the_behaviours.put(module_id, module);
		}
	}

	/** Remove a cell module **/
	public void removeCellModule(String module_id){
		the_behaviours.remove(module_id);
	}

	/** Get cell behaviour as a map **/
	public HashT<String, iBehaviour> getCellModulesMap() {
		return the_behaviours;
	}

	/** Get cell behaviour as a list **/
	public Collection<iBehaviour> getCellModules(){
		return the_behaviours.values();
	}

	@Override
	public double getRadiusOfActiveBiomass(){
		return 0;
	}

	@Override
	public double getVolumeOfActiveBiomass(){
		return 0;
	}

	@Override
	public iAgent divide(){
		return null;
	}

	/** Get specific cell module by module id **/
	public <T> T getCellModuleCasted(String id){
		return (T)getCellModule(id);
	}
	public iBehaviour getCellModule(String id){
		return the_behaviours.get(id);
	}

	/** Get specific cell module by module key **/
	public <T> T getCellModuleByKeyCasted(String key){
		return (T) getCellModuleByKey(key);
	}
	public iBehaviour getCellModuleByKey(String key){
		for(iBehaviour behaviour : the_behaviours.values())
			if(behaviour.getBehaviourType().equals(key))
				return behaviour;
		for(iBehaviour behaviour : the_behaviours.values())
			if(behaviour.getBehaviourId().equals(key))
				return behaviour;
		return null;
	}

	/**
	 * Get a cells active biomass radius
	 **/
	public void installAllWorldChemicals(){
		for(Chemical chemical : World.getInstance().getChemicals())
			getBody().addIntracellularChemical(chemical.getCopy());
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	 Getters n' setters         	////////////////////
	////////////////////////////////////////////////////////////////////////

	public int getID(){
		return id;
	}
	public String getType() {
		return type;
	}
	public void setType(String type) {
		this.type = type;
	}
	public void setColor(Color colour){
		getBody().setColor(colour);
	}
	public double getCreationTime(){
		return creation_time;
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException{
		id = is.readInt();
		type= is.readUTF();
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException{
		os.writeInt(id);
		os.writeUTF(type);
	}

}
