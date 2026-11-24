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

package simbiotics.library.devices.chemicals;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.model.World;
import simbiotics.utils.json.JSONObject;
import simbiotics.library.structures.Pair;
import simbiotics.library.structures.Position;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

public class qChemicalFieldImagerExporter extends Exporter {

	public String device_key;
	public String chemical_id;
	public String original_filepath;
	public boolean export_periodically = true;
	public int image_count;

	/** Constructors and copy **/
	public qChemicalFieldImagerExporter(){
		super();
	}
	public qChemicalFieldImagerExporter(String file_path, String device_key, String chemical_id, double period){
		super(file_path);
		this.device_key = device_key;
		this.chemical_id = chemical_id;
		this.period = period;
	}
	public qChemicalFieldImagerExporter(String file_path, double period){
		super(file_path);
		setPeriod(period);
	}
	public qChemicalFieldImagerExporter(String file_path, double period, String device_key){
		super(file_path);
		setPeriod(period);
		this.device_key = device_key;
	}
	public qChemicalFieldImagerExporter(double period, String device_key){
		super();
		setPeriod(period);
		this.device_key = device_key;
	}
	public qChemicalFieldImagerExporter getCopy(){
		qChemicalFieldImagerExporter substance_exporter = new qChemicalFieldImagerExporter(file_path, period);
		substance_exporter.device_key = device_key;
		substance_exporter.chemical_id = chemical_id;
		return substance_exporter;
	}

	/** Initialise the substance exporter for the given model **/
	public void init(Model model){
		super.init(model);
		if(model.getDevice(device_key) == null)
			model.defineDevice(new qChemicalFieldImager(), device_key);
		original_filepath = file_path;
	}


	/** Run method **/
	public void run(){
		if(!export_periodically)
			return;

		encodeImage();
	}

	public void refresh(){
		try{
			System.out.println("- Exporting to: \t\t["+ file_path +exporter_id+file_extension + "]");
		}catch(Exception e){
			System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
		}
	}

	/** Run method **/
	public void encodeImage() {
		HashMap<String, HashMap<Position, Pair<Double, Double>>> total_image = model.<qChemicalFieldImager>getDeviceCasted(device_key).automate();

		for(Map.Entry<String, HashMap<Position, Pair<Double, Double>>> chemical_image : total_image.entrySet()){
			String chemical_id = chemical_image.getKey();
			Exporter exporter = new Exporter(original_filepath, exporter_id+"_"+chemical_id+"_"+World.getInstance().getWorldTime());
			exporter.init(model);
			exporter.print("X");
			exporter.print("Y");
			exporter.print("Z");
			exporter.print("concentration");
			exporter.print("quantity");
			exporter.println();

			for(Map.Entry<Position, Pair<Double, Double>> position : chemical_image.getValue().entrySet()){
				exporter.print(String.valueOf(position.getKey().getX()));
				exporter.print(String.valueOf(position.getKey().getY()));
				exporter.print(String.valueOf(position.getKey().getZ()));
				exporter.print(String.valueOf(position.getValue().getKey()));
				exporter.print(String.valueOf(position.getValue().getValue()));
				exporter.println();
			}

			exporter.finish(true, false);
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