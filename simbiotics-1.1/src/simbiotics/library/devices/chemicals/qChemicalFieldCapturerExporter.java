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

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class qChemicalFieldCapturerExporter extends Exporter {

	public String device_key;
	public String chemical_id;
	public String original_filepath;
	public boolean export_periodically = true;
	public int image_count;

	/** Constructors and copy **/
	public qChemicalFieldCapturerExporter(){
		super();
	}
	public qChemicalFieldCapturerExporter(String file_path, String device_key, String chemical_id, double period){
		super(file_path);
		this.device_key = device_key;
		this.chemical_id = chemical_id;
		this.period = period;
	}
	public qChemicalFieldCapturerExporter(String file_path, double period){
		super(file_path);
		setPeriod(period);
	}
	public qChemicalFieldCapturerExporter(double period, String device_key){
		super();
		setPeriod(period);
		this.device_key = device_key;
	}
	public qChemicalFieldCapturerExporter(String file_path, double period, String device_key){
		super(file_path);
		setPeriod(period);
		this.device_key = device_key;
	}
	public qChemicalFieldCapturerExporter getCopy(){
		qChemicalFieldCapturerExporter substance_exporter = new qChemicalFieldCapturerExporter(file_path, period);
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
		HashMap<String, double[][][]> total_image = model.<qChemicalFieldCapturer>getDeviceCasted(device_key).automate();

		for(Map.Entry<String, double[][][]> chemical_image : total_image.entrySet()){
			String chemical_id = chemical_image.getKey();
			Exporter exporter = new Exporter(original_filepath, exporter_id+"_"+chemical_id+"_"+World.getInstance().getWorldTime());
			exporter.init(model);

			double[][][] image = chemical_image.getValue();

			boolean newline = true;
			boolean other_newline = true;

			if(image[0].length == 1)
				newline = false;


			if(image[0][0].length == 1)
				other_newline = false;

			for(int i = 0; i < image.length; i++){
				double[][] slice = image[i];
				for(int j = 0; j < slice.length; j++){
					double[] segment = slice[j];
					for(int k = 0; k < segment.length; k++){
						exporter.print(String.valueOf(segment[k]));
					}
					if(other_newline)
						exporter.println();
				}
				if(newline)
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