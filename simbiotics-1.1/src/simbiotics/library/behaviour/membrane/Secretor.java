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

public class Secretor extends Behaviour {
	public String chemical_id = "";
	public double secretion_rate = 0;

	/** Secretor Constructor **/
	public Secretor(){
		this.behaviour_type = "secretor";
	}
	public Secretor(String substanceID){
		this(substanceID, 0, true);
	}
	public Secretor(double secretion_rate){
		this("", secretion_rate);
	}
	public Secretor(String chemical_id, double secretion_rate){
		this(chemical_id, secretion_rate, true);
	}
	public Secretor(String chemical_id, double secretion_rate, boolean active){
		this.behaviour_type = "secretor";
		this.chemical_id = chemical_id;
		this.secretion_rate = secretion_rate;
		this.active = active;
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject module_data){
		chemical_id = module_data.getString("chemical_id");
		secretion_rate = module_data.getDouble("degradation_rate");
	}

	public void apply(){

	}

	/** Run function (called every iteration) - Secretes specified chemical into extracellular space at specified rate **/
	public void run(){
		if(!active) return;
		double secretion_amount = secretion_rate - (secretion_rate /4) + (secretion_rate /2 * Math.random());
		agent.getBody().modifyExtracellularQuantity(chemical_id, secretion_amount);
	}

	/** Set the substance ID this module is associated with **/
	public void setChemicalId(String substanceID) {
		this.chemical_id = substanceID;
	}

	/** Get the substance id this module associated with **/
	public String getChemicalId() {
		return chemical_id;
	}

	/** Set the secretion rate **/
	public void setSecretionRate(double secretionRate){
		this.secretion_rate = secretionRate;
	}

	/** Get the secretion rate **/
	public double getSecretionRate(){
		return secretion_rate;
	}
	
	/** Set whether the secretor is active **/
	public void activate(boolean active){
		this.active = active;
	}
	
	/** Get a copy of the secretor (for when mitosis occurs for example) **/
	public iBehaviour getCopy() {
		Secretor secretor = new Secretor(chemical_id, secretion_rate, active);
		secretor.inheritance_probability = inheritance_probability;
		secretor.behaviour_id = behaviour_id;
		return secretor;
	}
}