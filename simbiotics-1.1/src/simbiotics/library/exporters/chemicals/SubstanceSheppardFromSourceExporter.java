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

package simbiotics.library.exporters.chemicals;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.library.devices.chemicals.SubstanceSheppardFieldFromSource;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class SubstanceSheppardFromSourceExporter extends Exporter {

	private String device_key;
	private String substance_id;

	/** Constructors and copy **/
	public SubstanceSheppardFromSourceExporter(){
		super();
	}
	public SubstanceSheppardFromSourceExporter(String file, String device_key, String substance_id, double period){
		super(file);
		this.device_key = device_key;
		this.substance_id = substance_id;
		this.period = period;
	}
	public SubstanceSheppardFromSourceExporter(String file, double period){
		super(file);
		setPeriod(period);
	}
	public SubstanceSheppardFromSourceExporter getCopy(){
		return new SubstanceSheppardFromSourceExporter(file_path, period);
	}

	/** Initialise the substance exporter for the given model **/
	public void init(Model model){
		super.init(model);

		print("distance");
		println("concentration");

		if(model.getDevice(device_key) == null)
			model.defineDevice(new SubstanceSheppardFieldFromSource(), device_key);


	}

	/** Run method **/
	public void run(){

		// generate the distance -> concentration result map
		HashMap<Double, ArrayList<Double>> concentration = model.<SubstanceSheppardFieldFromSource>getDeviceCasted(device_key).automate(substance_id);

		// for all sample distances, print out all of the corresponding concentration values
		for(Map.Entry<Double, ArrayList<Double>> concentration_entry : concentration.entrySet())
			for(double concentration_value : concentration_entry.getValue())
				println(concentration_entry.getKey() + ", " + concentration_value);
		println();
		println();
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data){
		super.parseJSONParameters(exporters_data);
		device_key = exporters_data.has("device_key") ? exporters_data.getString("device_key") : "";
		substance_id = exporters_data.has("chemical_id") ? exporters_data.getString("chemical_id") : "";
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : 1;
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException {
		super.deserialize(is);
		substance_id = is.readUTF();
		device_key = is.readUTF();
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {
		super.serialize(os);
		os.writeUTF(substance_id);
		os.writeUTF(device_key);
	}
}