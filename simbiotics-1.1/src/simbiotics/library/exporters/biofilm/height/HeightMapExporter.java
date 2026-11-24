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

package simbiotics.library.exporters.biofilm.height;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.library.devices.biofilm_height.HeightData;
import simbiotics.library.devices.biofilm_height.HeightProfiler;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.engine.Constants;

import java.io.*;

public class HeightMapExporter extends Exporter {

	private int image_count;
	private String original_filepath;
	private boolean export_periodically;

	/** Constructors and copy **/
	public HeightMapExporter(){
		super();
		setExporterId("height_map");
	}
	public HeightMapExporter(double period){
		super();
		setPeriod(period);
		setExporterId("height_map");
	}
	public HeightMapExporter(String file, double period){
        super(file);
		setPeriod(period);
		setExporterId("height_map");
	}
	public HeightMapExporter getCopy(){
		return new HeightMapExporter(file_path, period);
	}

	/** Initialise the OD600 exporter for a given model **/
	public void init(Model model){
		super.init(model);
		original_filepath = file_path;
		if(model.getDeviceCasted("height_profiler") == null)
			model.defineDevice(new HeightProfiler(), "height_profiler");
		incrementFilepath();
		refresh();
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/**
	 * Run the biofilm height map at each iteration of the simulation
	 */
	public void run(){

		// encode the map describing the ibofilm height
		encodeMap(model.<HeightProfiler>getDeviceCasted("height_profiler").automate());

		// export the data
		finish();

		// increment the file path name and start the new exporter
		incrementFilepath();
		refresh();

	}

	/**
	 * Encode the biofilm height data map
	 *
	 * @param height_data	The height data which contains the map
	 */
	public void encodeMap(HeightData height_data){
		double[][] map = height_data.map;

		for(double[] row : map){
			for(double element : row)
				print(String.valueOf(processElement(element)));
			println();
		}
	}

	/**
	 * Process the element to be written to file (filter/modify values)
	 *
	 * @param element	The element to be processed
	 * @return			The processed element
	 */
	public double processElement(double element){
		if(element < 1e-2)
			element = 0;
		return element;
	}

	public void incrementFilepath(){
		file_path = original_filepath + (image_count++) + "_";
	}

	public void refresh(){
		try{
			System.out.println("- Exporting to: \t\t[" + file_path + exporter_id + file_extension + "]");
			file_writer = new FileWriter(file_path + exporter_id + file_extension);
			print_writer = new PrintWriter(file_writer);
		}catch(Exception e){
			System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
		}
	}

	public String currentFilePathAndName(){
		return file_path + exporter_id + file_extension;
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }



	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException{
		super.deserialize(is);
		image_count = is.readInt();
		original_filepath = is.readUTF();
		export_periodically = is.readBoolean();
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {
		super.serialize(os);
		os.writeInt(image_count);
		os.writeUTF(original_filepath);
		os.writeBoolean(export_periodically);
	}
}