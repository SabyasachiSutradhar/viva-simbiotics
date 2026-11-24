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
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.model.World;
import simbiotics.library.devices.chemicals.grid_samples.iGridSample;
import simbiotics.utils.json.JSONObject;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.Encoding;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class rGridCapturerExporter extends Exporter {


	public Axis[] axes;
	public double[] resolution;
	public double[] limit;
	public HashMap<Integer, Double> plane_locks;
	public Axis frame_axis = Axis.Z;

	public String original_filepath;
	public boolean export_periodically = true;
	public int image_count;
	public iGridSample sample_protocol;

	/** Constructors and copy **/
	public rGridCapturerExporter(){
		super();
		create();
	}
	public rGridCapturerExporter(double period){
		super();
		setPeriod(period);
		create();
	}
	public rGridCapturerExporter(String file_path, double period){
		super(file_path);
		setPeriod(period);
		create();
	}
	public rGridCapturerExporter getCopy(){
		rGridCapturerExporter substance_exporter = new rGridCapturerExporter(file_path, period);
		substance_exporter.addPlaneLocks(plane_locks);
		substance_exporter.frame_axis = frame_axis;
		return substance_exporter;
	}

	public void create(){
		axes = new Axis[]{Axis.X, Axis.Y, Axis.Z};
		resolution = World.getInstance().getGridResolutionValues();
		plane_locks = new HashMap<>();
	}

	/** Initialise the substance sampler **/
	public void init(Model model){
		super.init(model, false);
		original_filepath = file_path;
		limit = new double[axes.length];
		for(int i = 0; i < axes.length; i++)
			limit[i] = World.getInstance().getMaxBounds()[axes[i].ordinal()];
	}

	public boolean planeLock(Axis axis){
		for(Map.Entry<Integer, Double> plane_lock : plane_locks.entrySet())
			if(plane_lock.getKey() == axis.ordinal())
				return true;
		return false;
	}

	public double getPlane(Axis axis){
		return plane_locks.get(axis);
	}

	public void setFrameAxis(Axis frame_axis){
		this.frame_axis = frame_axis;
	}

	public void setSampleProtocol(iGridSample sample_protocol){
		this.sample_protocol = sample_protocol;
	}

	/** Run method **/
	public void run(){
		if(!export_periodically)
			return;
		Encoding encoding = new Encoding();
		encoding.addData("exporter", this);
		sample_protocol.encodeImage(encoding);
	}

	public void refresh(){
		try{
			System.out.println("- Exporting to: \t\t["+ file_path +exporter_id+file_extension + "]");
		}catch(Exception e){
			System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
		}
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data){
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : 1;
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }

	public void addPlaneLocks(HashMap<Integer, Double> plane_locks){
		for(Map.Entry<Integer, Double> plane_lock : plane_locks.entrySet())
			this.plane_locks.put(plane_lock.getKey(), plane_lock.getValue());
	}
	public void addPlaneLocks(Pair<Integer, Double>... plane_locks){
		for(Pair<Integer, Double> plane_lock : plane_locks)
			this.plane_locks.put(plane_lock.key, plane_lock.value);
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException {
		super.deserialize(is);
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {
		super.serialize(os);
	}
}