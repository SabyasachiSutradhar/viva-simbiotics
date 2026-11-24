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

package simbiotics.utils.tools.model_encoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.util.ArrayList;
import java.util.HashMap;

public class PopulationEncoding extends Encoding {

	/** Constructors **/
    public PopulationEncoding(){
		addData("id", "");
		addData("instances", new HashMap<Long, iEncoding>());
	}
	public PopulationEncoding(String id){
		addData("id", id);
		addData("instances", new HashMap<Long, iEncoding>());
    }
    public PopulationEncoding(String id, HashMap<Long, iEncoding> instances){
		addData("id", id);
		addData("instances", instances);
    }

	/** Getters and setters **/
    public void addInstance(iEncoding instance){
		Object data = instance.getData("geometry id");
		Long geometry_id = null;
		if(data == null)
			geometry_id = Long.valueOf(this.<HashMap<Long, iEncoding>>getData("instances").size());
		else
			geometry_id = Long.valueOf(String.valueOf(data));

		this.<HashMap<Long, iEncoding>>getData("instances").put(geometry_id, instance);
    }
	public HashMap<Long, iEncoding> getInstances() {
		return getData("instances");
	}
	public <T> T getCastedInstances() {
		return getData("instances");
	}
	public void setInstances(ArrayList<iEncoding> instances) {
		addData("instances", instances);
	}
	public String getID() {
		return getData("id");
	}

}