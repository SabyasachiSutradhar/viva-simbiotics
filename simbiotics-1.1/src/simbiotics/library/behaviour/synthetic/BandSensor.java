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

package simbiotics.library.behaviour.synthetic;

import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.engine.Library;
import simbiotics.library.behaviour.membrane.Sensor;
import simbiotics.plugs.interfaces.iTrigger;
import simbiotics.utils.json.JSONArray;
import simbiotics.utils.json.JSONObject;

import java.util.ArrayList;

public class BandSensor extends Sensor {
	protected String substanceID;
	protected ArrayList<iTrigger> activate_triggers = new ArrayList<>();
	protected ArrayList<iTrigger> deactive_triggers = new ArrayList<>();
	protected double lower_threshold, upper_threshold;
	protected boolean active;

	/** Sensor Constructor(s) **/
	public BandSensor(){}
	public BandSensor(String substanceID, double lower_threshold, double upper_threshold, ArrayList<iTrigger> activate_triggers, ArrayList<iTrigger> deactive_triggers){
		this.substanceID = substanceID;
		this.lower_threshold = lower_threshold;
		this.upper_threshold = upper_threshold;
		this.active = false;

		// add all of the defined triggers to the hashmap (with the same threshold)
		for(iTrigger trigger: activate_triggers)
			this.activate_triggers.add(trigger);
		for(iTrigger trigger: deactive_triggers)
			this.deactive_triggers.add(trigger);
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject module_data){
		substanceID = module_data.getString("chemical_id");

		JSONArray triggers_array = module_data.getJSONArray("triggers");
		for(int i = 0; i < triggers_array.length(); i++){
			JSONObject trigger_data = triggers_array.getJSONObject(i);
			iTrigger trigger = Library.getTrigger(trigger_data.getString("trigger_id"));
			trigger.parseJSONParameters(trigger_data);
		/////////////finish trhfds
		}
	}

	/** Run function (called every iteration) - senses the specified chemical concentration, executes assigned triggers if associated threshold is reached **/
	public void run(){
		// Get the extracellular concentration of the specified substance
		double concentration = agent.getBody().getExtracellularConcentration(substanceID);

		// Check whether any trigger should execute
		if(active){
			if(concentration < lower_threshold || concentration > upper_threshold) {
				active = false;
				for(iTrigger trigger : deactive_triggers) trigger.execute(agent);
			}
		}else{
			if(concentration > lower_threshold && concentration < upper_threshold){
				active = true;
				for(iTrigger trigger : activate_triggers) trigger.execute(agent);
			}
		}
	}

	/** Get a copy of the cell module **/
	public iBehaviour getCopy(){
		ArrayList<iTrigger> new_active_triggers = new ArrayList<iTrigger>(activate_triggers);
		ArrayList<iTrigger> new_deactive_triggers = new ArrayList<iTrigger>(deactive_triggers);
		return new BandSensor(substanceID, lower_threshold, upper_threshold, new_active_triggers, new_deactive_triggers);
	}
}
