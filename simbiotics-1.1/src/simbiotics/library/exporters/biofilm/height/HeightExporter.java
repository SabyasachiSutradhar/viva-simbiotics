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
import simbiotics.core.model.World;
import simbiotics.library.devices.biofilm_height.HeightData;
import simbiotics.library.devices.biofilm_height.HeightProfiler;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.engine.Constants;

public class HeightExporter extends Exporter {

	/** Constructors and copy **/
	public HeightExporter(){
		super();
		setExporterId("biofilm_height");
	}
	public HeightExporter(double period){
		super();
		setPeriod(period);
		setExporterId("biofilm_height");
	}
	public HeightExporter(String file, double period){
        super(file);
		setPeriod(period);
		setExporterId("biofilm_height");
	}
	public HeightExporter getCopy(){
		return new HeightExporter(file_path, period);
	}

	/** Initialise the OD600 exporter for a given model **/
	public void init(Model model){
		super.init(model);
		print("time");
		print("average");
		print("sd");
		print("cv");
		print("max");
		println("cells");
		if(model.getDeviceCasted("height_profiler") == null)
			model.defineDevice(new HeightProfiler(), "height_profiler");
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data){
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/** Run method **/
	public void run(){
		double time = World.getInstance().getWorldTime();
		encodeHeight(model.<HeightProfiler>getDeviceCasted("height_profiler").automate(), time);
	}

	public void encodeHeight(HeightData height_data, double time){
		print(String.valueOf(time));
		print(String.valueOf(height_data.average));
		print(String.valueOf(height_data.sd));
		print(String.valueOf(height_data.cv));
		print(String.valueOf(height_data.max));
		println(String.valueOf(World.getInstance().getCellList().size()));
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}