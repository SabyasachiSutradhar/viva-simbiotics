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

package simbiotics.library.behaviour.membrane;

import simbiotics.library.agents.Cell;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import simbiotics.core.engine.Library;
import simbiotics.plugs.interfaces.iTrigger;
import simbiotics.utils.json.JSONArray;
import simbiotics.utils.json.JSONObject;

public class Sensor extends Behaviour {
	public String substance_id = "";
	protected HashMap<iTrigger, Double> triggers = new HashMap<iTrigger, Double>();
	protected double global_threshold;
	
	/** Sensor Constructor(s) **/
	public Sensor(){
		this.behaviour_type = "sensor";
	}
	public Sensor(String substance_id){
		this.behaviour_type = "sensor";
		this.substance_id = substance_id;

	}
	public Sensor(String substance_id, double threshold, ArrayList<iTrigger> triggers){
		this.behaviour_type = "sensor";
		this.substance_id = substance_id;
		this.global_threshold = threshold;

		// add all of the defined triggers to the hashmap (with the same threshold)
		for(iTrigger trigger: triggers)	this.triggers.put(trigger, threshold);
	}
	public Sensor(String substance_id, double threshold, iTrigger... triggers){
		this.behaviour_type = "sensor";
		this.substance_id = substance_id;
		this.global_threshold = threshold;

		// add all of the defined triggers to the hashmap (with the same threshold)
		for(iTrigger trigger: triggers)	this.triggers.put(trigger, threshold);
	}
	public Sensor(String substance_id, HashMap<iTrigger, Double> triggers){
		this.behaviour_type = "sensor";
		this.substance_id = substance_id;
		this.global_threshold = 0;
		this.triggers = triggers;
	}

	public void apply(){

	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject module_data){
		substance_id = module_data.getString("chemical_id");

		if(!module_data.has("triggers")) return;
		JSONArray triggers_array = module_data.getJSONArray("triggers");
		for(int i = 0; i < triggers_array.length(); i++){
			JSONObject trigger_data = triggers_array.getJSONObject(i);
			iTrigger trigger = Library.getTrigger(trigger_data.getString("trigger_id"));
			trigger.parseJSONParameters(trigger_data);
			triggers.put(trigger, trigger_data.getDouble("threshold"));
		}
	}

	/** Run function (called every iteration) - senses the specified chemical concentration, executes assigned triggers if associated threshold is reached **/
	public void run(){
		// Get the extracellular concentration of the specified substance
		double concentration = agent.getBody().getExtracellularConcentration(substance_id);

		// Check whether any trigger should execute
		for(Map.Entry<iTrigger, Double> entry : triggers.entrySet()) if(concentration > entry.getValue()) entry.getKey().execute(agent);
	}

	/** Set the triggers for the sensor **/
	public void setTriggers(HashMap<iTrigger, Double> triggers){
		this.triggers = triggers;
	}

	/** Attach (add) the thresholds and triggers for the sensor **/
	public void attachTriggers(HashMap<Double, iTrigger> newTriggers){
		for(Map.Entry<Double, iTrigger> entry : newTriggers.entrySet()) this.triggers.put(entry.getValue(), entry.getKey());
	}

	/** Attach (add) the triggers for the sensor (using the global threshold for this sensor [parameter to constructor]) **/
	public void attachTriggers(ArrayList<iTrigger> newTriggers){
		for(iTrigger trigger : newTriggers) this.triggers.put(trigger, global_threshold);
	}

	/** Get the map of triggers (threshold, trigger) **/
	public HashMap<iTrigger, Double> getTriggersMap(){
		return triggers;
	}

	/** Get the list of triggers **/
	public Collection<iTrigger> getTriggers(){
		return triggers.keySet();
	}

	/** Set the cell **/
	public void setCell(Cell cell){
		this.agent = cell;
		for(iTrigger trigger: triggers.keySet())
			trigger.setCell(cell);
	}

	/** Get a copy of the cell module **/
	public iBehaviour getCopy(){
		HashMap<iTrigger, Double> copied_triggers = new HashMap<iTrigger, Double>(triggers);
		Sensor sensor = new Sensor(substance_id, copied_triggers);
		sensor.inheritance_probability = inheritance_probability;
		sensor.behaviour_id = behaviour_id;
		return sensor;
	}

	/** Get the substance id related to this sensor **/
	public String getSubstanceId(){
		return substance_id;
	}
}
