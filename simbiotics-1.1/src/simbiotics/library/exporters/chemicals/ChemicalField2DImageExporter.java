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

import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.library.devices.chemicals.ChemicalFeld2DImager;
import simbiotics.utils.json.JSONObject;

import java.io.*;

public class ChemicalField2DImageExporter extends Exporter {

	public String device_key;
	public String chemical_id;
	public String original_filepath;
	public boolean export_periodically = true;
	public int image_count;

	/** Constructors and copy **/
	public ChemicalField2DImageExporter(){
		super();
	}
	public ChemicalField2DImageExporter(String file, String device_key, String chemical_id, double period){
		super(file);
		this.device_key = device_key;
		this.chemical_id = chemical_id;
		this.period = period;
	}
	public ChemicalField2DImageExporter(String file, double period){
		super(file);
		setPeriod(period);
	}
	public ChemicalField2DImageExporter(double period, String device_key){
		super();
		setPeriod(period);
		this.device_key = device_key;
	}
	public ChemicalField2DImageExporter getCopy(){
		ChemicalField2DImageExporter substance_exporter = new ChemicalField2DImageExporter(file_path, period);
		substance_exporter.device_key = device_key;
		substance_exporter.chemical_id = chemical_id;
		return substance_exporter;
	}

	/** Initialise the substance exporter for the given model **/
	public void init(Model model){
		super.init(model);
		if(model.getDevice(device_key) == null)
			model.defineDevice(new ChemicalFeld2DImager(Axis.X, 1.0, Axis.Y, 1.0, World.getInstance().getPhysicsSolver().getPlane()), device_key);

		original_filepath = file_path;

	}


	/** Run method **/
	public void run(){
		if(!export_periodically)
			return;

		encodeImage();
		finish();
		file_path = original_filepath + (image_count++) + "_";
		refresh();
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

	/** Run method **/
	public void encodeImage(){
		double[][] concentration = model.<ChemicalFeld2DImager>getDeviceCasted(device_key).automate(chemical_id);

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