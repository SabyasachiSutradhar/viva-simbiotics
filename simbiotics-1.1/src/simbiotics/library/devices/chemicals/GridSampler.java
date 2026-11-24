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
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.Encoding;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class GridSampler extends Exporter {
	public Axis[] axes = new Axis[3];
	public double[] resolution = new double[3];
	protected double[] limit = new double[3];
	public HashMap<Axis, Double> plane_locks = new HashMap<>();
	public Axis frame_axis = Axis.Z;
	public ArrayList<iGridSample> grid_samples = new ArrayList<>();

	protected String original_filepath;
	public boolean export_periodically = true;
	protected int image_count;

	public boolean include_exporter_name = false;

	/** Constructors and copy **/
	public GridSampler(){
		super();
		this.exporter_id = "grid_sampler";
		this.exporter_type = "grid_sampler";
		create();
	}
	public GridSampler(double period){
		super();
		this.exporter_id = "grid_sampler";
		this.exporter_type = "grid_sampler";
		setPeriod(period);
		create();
	}
	public GridSampler(String file_path, double period){
		super(file_path);
		this.exporter_id = "grid_sampler";
		this.exporter_type = "grid_sampler";
		setPeriod(period);
		create();
	}
	public GridSampler getCopy(){
		GridSampler substance_exporter = new GridSampler(file_path, period);
		substance_exporter.addPlaneLocks(plane_locks);
		substance_exporter.frame_axis = frame_axis;
		substance_exporter.resolution = resolution;
		substance_exporter.exporter_id = exporter_id;
		substance_exporter.exporter_type = exporter_type;
		return substance_exporter;
	}

	public void create(){
		axes = new Axis[]{Axis.X, Axis.Y, Axis.Z};
		try{
			resolution = World.getInstance().getGridResolutionValues();
		}catch(Exception e){}
		plane_locks = new HashMap<>();
	}

	public void forceResolution(double[] resolution){
		this.resolution = resolution;
	}

	/** Initialise the substance sampler **/
	public void init(Model model){
		super.init(model, false);
		original_filepath = file_path;
		resolution = World.getInstance().getGridResolutionValues();
		limit = new double[axes.length];
		for(int i = 0; i < axes.length; i++)
			limit[i] = World.getInstance().getMaxBounds()[axes[i].ordinal()];
	}

	public boolean planeLock(Axis axis){
		for(Map.Entry<Axis, Double> plane_lock : plane_locks.entrySet())
			if(plane_lock.getKey().ordinal() == axis.ordinal())
				return true;
		return false;
	}

	public double getPlane(Axis axis){
		return plane_locks.get(axis);
	}

	public void setFrameAxis(Axis frame_axis){
		this.frame_axis = frame_axis;
	}

	public void addSample(iGridSample sample_protocol){
		if(grid_samples == null)
			grid_samples = new ArrayList<>();
		grid_samples.add(sample_protocol);
	}

	/** Run method **/
	public void run(){
		if(!export_periodically)
			return;

		for(iGridSample sample_protocol : grid_samples){
			Encoding encoding = new Encoding();
			encoding.addData("exporter", this);
			sample_protocol.encodeImage(encoding);
		}

	}

	public void refresh(){
		try{
			System.out.println("- Exporting to: \t\t["+ file_path +exporter_id+file_extension + "]");
		}catch(Exception e){
			System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
		}
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }

	public void addPlaneLocks(HashMap<Axis, Double> plane_locks){
		for(Map.Entry<Axis, Double> plane_lock : plane_locks.entrySet())
			this.plane_locks.put(plane_lock.getKey(), plane_lock.getValue());
	}
	public void addPlaneLocks(Pair<Axis, Double>... plane_locks){
		for(Pair<Axis, Double> plane_lock : plane_locks)
			this.plane_locks.put(plane_lock.key, plane_lock.value);
	}
	public String getOriginalFilepath(){
		return original_filepath;
	}
	public double[] getLimit(){
		return limit;
	}
	public void includeExporterName(boolean include_exporter_name){
		this.include_exporter_name = include_exporter_name;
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