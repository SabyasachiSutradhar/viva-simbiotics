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

import cx3dp.utilities.Matrix;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.model.World;
import simbiotics.utils.maths.Maths;

import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class MicrosensorRadialExporter extends Exporter {

	protected String device_key;
	public String chemical_id = "";
	protected String original_filepath;
	protected int file_count;
	public boolean separate_files = true;
	public double resolution = 5;
	public double[] source_position;
	public boolean interpolated = false;

	/** Constructors and copy **/
	public MicrosensorRadialExporter(){
		super();
		this.exporter_type = "radial_concentration";
	}
	public MicrosensorRadialExporter(String file, String device_key, String chemical_id, double period){
		super(file);
		this.exporter_type = "radial_concentration";
		this.device_key = device_key;
		this.chemical_id = chemical_id;
		this.period = period;
	}
	public MicrosensorRadialExporter(double period){
		super();
		this.exporter_type = "radial_concentration";
		this.period = period;
	}
	public MicrosensorRadialExporter(String file, double period){
		super(file);
		setPeriod(period);
	}
	public MicrosensorRadialExporter getCopy(){
		MicrosensorRadialExporter radial = new MicrosensorRadialExporter(file_path, period);
		radial.exporter_type = exporter_type;
		radial.exporter_id = exporter_id;
		radial.chemical_id = chemical_id;
		radial.source_position = source_position == null ? Maths.generateEmpty3DVector() : source_position.clone();
		radial.resolution = resolution;
		radial.interpolated = interpolated;
		radial.separate_files = separate_files;
		return radial;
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

		print("distance");
		println("concentration");
	}


	public void setSourcePosition(double[] source_position){
		this.source_position = source_position;
	}

	/** Run method **/
	public void run(){
		World world = World.getInstance();
		double margin = 0.01;

		// generate the distance -> concentration result map
		double[] world_dimension = world.getMaxBounds();
		HashMap<Double, ArrayList<Double>> concentration_data = new HashMap<>();

		double[] position = new double[3];
		for(double x = -world_dimension[0] + margin; x < world_dimension[0]; x += resolution){
			for(double y = -world_dimension[1] + margin; y < world_dimension[1]; y += resolution){
				for(double z = -world_dimension[2] + margin; z < world_dimension[2]; z += resolution){
					position[0] = x;
					position[1] = y;
					position[2] = z;

					if(!world.isInBounds(position))
						continue;

					double distance = Matrix.norm(world.getShortestVectorBetween(position, source_position));
					double concentration = interpolated ? world.getExtracellularSheppardConcentration(chemical_id, position) : world.getExtracellularConcentration(chemical_id, position);

					if(!concentration_data.containsKey(distance))
						concentration_data.put(distance, new ArrayList<Double>());
					concentration_data.get(distance).add(concentration);
				}
			}
		}

		// for all sample distances, print out all of the corresponding concentration values
		for(Map.Entry<Double, ArrayList<Double>> concentration_entry : concentration_data.entrySet())
			for(double concentration_value : concentration_entry.getValue())
				println(concentration_entry.getKey() + ", " + concentration_value);
		println();

		if(!separate_files)
			return;

		finish();
		updateFileName();
		refresh();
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

	public void setDeviceKey(String deviceKey){
		this.device_key = deviceKey;
	}
}