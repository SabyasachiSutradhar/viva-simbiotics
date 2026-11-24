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

package simbiotics.library.exporters.grid_sampler;

import simbiotics.utils.json.JSONObject;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.devices.chemicals.GridSamplerOld;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

public class GridSamplerExporter extends Exporter {

	private String device_key;
	private String substance_id;

	/** Constructors and copy **/
	public GridSamplerExporter(){
		super();
        setExporterType("substance_sampler");
	}
	public GridSamplerExporter(String file, String device_key, String substance_id, double period){
		super(file);
		this.device_key = device_key;
		this.substance_id = substance_id;
		this.period = period;
        setExporterType("substance_sampler");
	}
	public GridSamplerExporter(String device_key, String substance_id, double period){
		super();
		this.device_key = device_key;
		this.substance_id = substance_id;
		this.period = period;
        setExporterType("substance_sampler");
	}
	public GridSamplerExporter(String file, double period){
		super(file);
		setPeriod(period);
        setExporterType("substance_sampler");
	}
	public GridSamplerExporter getCopy(){
		return new GridSamplerExporter(file_path, period);
	}

	/** Initialise the substance exporter for the given model **/
	public void init(Model model){
		super.init(model);

		if(model.getDevice(device_key) == null)
			model.defineDevice(new GridSamplerOld(), device_key);

		boolean print_line = false;
		ArrayList<Axis> axes = model.<GridSamplerOld>getDeviceCasted(device_key).getSampledAxes();
		int n = 0;
		for(Axis axis : Axis.values()){
			for(int i = 0; i < axes.size(); i++){
				if(n++ == axes.size()-1)
					print_line = true;

				if(axis == axes.get(i)){
					if(print_line)
						println(axis.toString());
					else
						print(axis.toString());
					n++;
					break;
				}
			}
		}
	}

	/** Run method **/
	public void run(){
		double[][] concentration = model.<GridSamplerOld>getDeviceCasted(device_key).automate(substance_id);

		for(int i = 0; i < concentration[0].length; i++){
			for(int j = 0; j < concentration.length; j++)
				print(String.valueOf(concentration[j][i]));
			println();
		}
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