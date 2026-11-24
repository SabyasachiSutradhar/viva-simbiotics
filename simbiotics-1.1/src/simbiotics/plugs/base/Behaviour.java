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

import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;
import simbiotics.utils.maths.Volume;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

public abstract class Behaviour implements iBehaviour {

	@DomainBinding(target="behaviours")
	public String behaviour_id = "";

	@TypeBinding(type="behaviours")
	public String behaviour_type = "";

	public boolean active = true;
	public double inheritance_probability = 1.0;
	protected iAgent agent;
	protected Volume inert_biomass;

	/** Behaviour Constructor(s) **/
	public Behaviour() {
		this(true, 1.0);
	}
	public Behaviour(String behaviour_type){
		this.behaviour_type = behaviour_type;
		this.behaviour_id = behaviour_type;
	}
	public Behaviour(boolean active){
		this(active, 1.0);
	}

	public Behaviour(boolean active, double inheritance_probability){
		setActive(active);
		setCopyOnDivide(inheritance_probability);
	}

	/** Execute (run) the cell behaviour - toggled by 'active' field **/
	public void execute(){
		if(active)
			run();
	}

	/** Run the module at each iteration **/
	public abstract void run();
	public abstract void apply();

	/** Get a copy of the module */
	public abstract iBehaviour getCopy();

	/** Get a copy of the module */
	public iBehaviour divide(double ratio){
		return getCopy();
	}

	/** Get the cell this module is associated with **/
	public iAgent getAgent() {
		return agent;
	}

	/** Set the cell this module is associated with **/
	public void setAgent(iAgent cell) {
		this.agent = cell;
	}

	/** Set the module ID **/
	public void setBehaviourId(String module_id){
		this.behaviour_id = module_id;
	}

	/** Set the module type **/
	public void setBehaviourType(String module_type){
		this.behaviour_type = module_type;
	}

	/** Get the module type **/
	public String getBehaviourType(){
		return behaviour_type;
	}

	/** Get the module ID **/
	public String getBehaviourId(){
		return behaviour_id;
	}

	/** Returns true if the module is currently active **/
	public boolean isActive(){
		return active;
	}

	/** Set whether the module is currently active or not **/
	public void setActive(boolean active){
		this.active = active;
	}

	/** Set whether the module is copied on divide **/
	public void setCopyOnDivide(double copy_on_divide){
		this.inheritance_probability = copy_on_divide;
	}

	/** Returns true if this module is copied upon mitosis (for child cell) **/
	public boolean isCopiedWhenCellDivides() {
		return inheritance_probability > 0;
	}

	public double getInheritanceProbability(){
		return inheritance_probability;
	}
	public void setInheritanceProbability(double inheritance_probability){
		this.inheritance_probability = inheritance_probability;
	}
	public boolean hasVolume(){
		return false;
	}

	public double getVolume(){
		return 0;
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException{
		behaviour_type = is.readUTF();
		active = is.readBoolean();
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {
		os.writeUTF(behaviour_type);
		os.writeBoolean(active);
	}

}
