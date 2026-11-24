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
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.tools.model_encoding.Encoding;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

public class qGridCapturerExporter extends Exporter {

	public String device_key;
	public String chemical_id;
	public String original_filepath;
	public boolean export_periodically = true;
	public int image_count;
	public iGridSample sample_protocol;

	/** Constructors and copy **/
	public qGridCapturerExporter(){
		super();
	}
	public qGridCapturerExporter(String file_path, String device_key, String chemical_id, double period){
		super(file_path);
		this.device_key = device_key;
		this.chemical_id = chemical_id;
		this.period = period;
	}
	public qGridCapturerExporter(String file_path, double period){
		super(file_path);
		setPeriod(period);
	}
	public qGridCapturerExporter(double period, String device_key){
		super();
		setPeriod(period);
		this.device_key = device_key;
	}
	public qGridCapturerExporter(String file_path, double period, String device_key){
		super(file_path);
		setPeriod(period);
		this.device_key = device_key;
	}
	public qGridCapturerExporter getCopy(){
		qGridCapturerExporter substance_exporter = new qGridCapturerExporter(file_path, period);
		substance_exporter.device_key = device_key;
		substance_exporter.chemical_id = chemical_id;
		return substance_exporter;
	}

	/** Initialise the substance exporter for the given model **/
	public void init(Model model){
		super.init(model, false);
		if(model.getDevice(device_key) == null)
			model.defineDevice(new qChemicalFieldImager(), device_key);
		original_filepath = file_path;
	}

	public void setSampleProtocol(iGridSample sample_protocol){
		this.sample_protocol = sample_protocol;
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
		Encoding encoding = new Encoding();
		encoding.addData("exporter", this);
		sample_protocol.encodeImage(encoding);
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