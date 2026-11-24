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

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.utils.json.JSONObject;

public class Degrader extends Behaviour {
	protected String substance_id;
	protected double degradation_rate;

	/** Secretor Constructor **/
	public Degrader(){
		this.behaviour_type = "degrader";
	}
	public Degrader(String substance_id){
		this(substance_id, 0, true);
	}
	public Degrader(double degradation_rate){
		this("", degradation_rate);
	}
	public Degrader(String substance_id, double degradation_rate){
		this(substance_id, degradation_rate, true);
	}
	public Degrader(String substance_id, double degradation_rate, boolean active){
		this.behaviour_type = "degrader";
		this.substance_id = substance_id;
		this.degradation_rate = degradation_rate;
		this.active = active;
	}
    public iBehaviour getCopy() {
        return new Degrader(substance_id, degradation_rate, active);
    }

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject module_data){
		substance_id = module_data.getString("chemical_id");
		degradation_rate = module_data.getDouble("degradation_rate");
	}

	public void apply(){

	}

	/** Run function (called every iteration) - Secretes specified chemical into extracellular space at specified rate **/
	public void run(){
		//if(!active) return;
		double degradation_amount = degradation_rate - (degradation_rate /4) + ((degradation_rate / 2) * Math.random());
        agent.getBody().modifyExtracellularQuantity(substance_id, degradation_amount);
	}

	/** Set the substance ID this module is associated with **/
	public void setSubstanceID(String substanceID) {
		this.substance_id = substanceID;
	}

	/** Get the substance id this module associated with **/
	public String getSubstanceID() {
		return substance_id;
	}

	/** Set the secretion rate **/
	public void setSecretionRate(double secretionRate){
		this.degradation_rate = secretionRate;
	}

	/** Get the secretion rate **/
	public double getSecretionRate(){
		return degradation_rate;
	}
	
	/** Set whether the secretor is active **/
	public void activate(boolean active){
		this.active = active;
	}

}