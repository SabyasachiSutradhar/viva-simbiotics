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
import simbiotics.library.devices.chemicals.SubstanceSheppardField;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class SubstanceSheppardExporter extends Exporter {

	private String device_key;
	private String substance_id;

	/** Constructors and copy **/
	public SubstanceSheppardExporter(){
		super();
	}
	public SubstanceSheppardExporter(String file, String device_key, String substance_id, double period){
		super(file);
		this.device_key = device_key;
		this.substance_id = substance_id;
		this.period = period;
	}
	public SubstanceSheppardExporter(String file, double period){
		super(file);
		setPeriod(period);
	}
	public SubstanceSheppardExporter getCopy(){
		return new SubstanceSheppardExporter(file_path, period);
	}

	/** Initialise the substance exporter for the given model **/
	public void init(Model model){
		super.init(model);

		if(model.getDevice(device_key) == null)
			model.defineDevice(new SubstanceSheppardField(), device_key);


	}

	/** Run method **/
	public void run(){

		//double[][] concentration = model.<SubstanceSheppardField>getDeviceCasted(device_key).automate(chemical_id);
		HashMap<double[], Double> concentration = model.<SubstanceSheppardField>getDeviceCasted(device_key).automate(substance_id);

		/*for(int i = 0; i < concentration[0].length; i++){
			for(int j = 0; j < concentration.length; j++)
				print(String.valueOf(concentration[j][i]));
			println();
		}*/
		for(Map.Entry<double[], Double> concentration_entry : concentration.entrySet())
			println(concentration_entry.getKey()[0] + ", " + concentration_entry.getKey()[2] + ", " + concentration_entry.getValue());
		//println();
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