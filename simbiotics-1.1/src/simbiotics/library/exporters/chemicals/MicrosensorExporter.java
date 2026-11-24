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
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.Microsensor;
import simbiotics.utils.json.JSONObject;

import java.io.*;
import java.util.ArrayList;

public class MicrosensorExporter extends Exporter {

	public String device_key = "";
	public String chemical_id = "";
	protected String original_filepath;
	protected int file_count;
	public boolean separate_files = true;


	/** Constructors and copy **/
	public MicrosensorExporter(){
		super();
		this.separate_files = true;
		setExporterType("microsensor");
	}
	public MicrosensorExporter(String file, String device_key, String chemical_id, double period){
		super(file);
		this.device_key = device_key;
		this.chemical_id = chemical_id;
		this.period = period;
		this.separate_files = true;
		setExporterType("microsensor");
	}
	public MicrosensorExporter(String device_key, String chemical_id, double period){
		super();
		this.device_key = device_key;
		this.chemical_id = chemical_id;
		this.period = period;
		this.separate_files = true;
        setExporterType("microsensor");
	}
	public MicrosensorExporter(String file, double period){
		super(file);
		this.separate_files = true;
		setPeriod(period);
        setExporterType("microsensor");
	}
	public MicrosensorExporter getCopy(){
		MicrosensorExporter microsensor_exporter = new MicrosensorExporter(file_path, period);
		microsensor_exporter.separate_files = separate_files;
		microsensor_exporter.chemical_id = chemical_id;
		microsensor_exporter.device_key = device_key;
		microsensor_exporter.exporter_id = exporter_id;
		microsensor_exporter.exporter_type = exporter_type;
		return microsensor_exporter;
	}

	/** Initialise the substance exporter for the given model **/
	public void init(Model model){
		double time = World.getInstance().getWorldTime();
		this.model = model;
		started = true;
		resolveFilePath();
		last_run = time - (2*period);

		original_filepath = file_path;

		updateFileName();
		refresh();

		if(model.getDevice(device_key) == null)
			model.defineDevice(new Microsensor(), device_key);

		writeFileHeaders();

	}

	public void writeFileHeaders(){
		boolean print_line = false;
		ArrayList<Axis> axes = model.<Microsensor>getDeviceCasted(device_key).getSampledAxes();
		int n = 0;
		for(Axis axis : Axis.values()){
			for(int i = 0; i < axes.size(); i++){
				if(n == axes.size()-1)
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
		double[][] concentration = model.<Microsensor>getDeviceCasted(device_key).automate(chemical_id);

		for(int i = 0; i < concentration[0].length; i++){
			for(int j = 0; j < concentration.length; j++)
				print(String.valueOf(concentration[j][i]));
			println();
		}
		println();

		if(!separate_files)
			return;

		finish();
		updateFileName();
		refresh();
		writeFileHeaders();
	}

	public void updateFileName(){
		file_path = original_filepath + (file_count++) + "_" + chemical_id + "_";
	}

	public void refresh(){
		try{
			System.out.println("- Exporting to: \t\t["+ file_path +exporter_id+file_extension + "]");
			file_writer = new FileWriter(file_path+exporter_id+file_extension);
			print_writer = new PrintWriter(file_writer);
		}catch(Exception e){
			System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
		}
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data){
		super.parseJSONParameters(exporters_data);
		device_key = exporters_data.has("device_key") ? exporters_data.getString("device_key") : "";
		chemical_id = exporters_data.has("chemical_id") ? exporters_data.getString("chemical_id") : "";
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : 1;
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
	public void setSeparateFiles(boolean separate_files){
		this.separate_files = separate_files;
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException {
		super.deserialize(is);
		chemical_id = is.readUTF();
		device_key = is.readUTF();
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {
		super.serialize(os);
		os.writeUTF(chemical_id);
		os.writeUTF(device_key);
	}
}