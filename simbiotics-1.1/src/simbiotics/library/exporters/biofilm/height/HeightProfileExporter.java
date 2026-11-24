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

public class HeightProfileExporter extends Exporter {

	public HeightExporter height_exporter;
	public HeightMapExporter map_exporter;

	/** Constructors and copy **/
	public HeightProfileExporter(){
		super();
		height_exporter = new HeightExporter();
		map_exporter = new HeightMapExporter();
	}
	public HeightProfileExporter(double period){
		super();
		setPeriod(period);
		height_exporter = new HeightExporter(period);
		map_exporter = new HeightMapExporter(period);
	}
	public HeightProfileExporter(String file, double period){
        super(file);
		setPeriod(period);
		height_exporter = new HeightExporter(file, period);
		map_exporter = new HeightMapExporter(file, period);
	}
	public HeightProfileExporter getCopy(){
		return new HeightProfileExporter(file_path, period);
	}

	/** Initialise the OD600 exporter for a given model **/
	public void init(Model model){
		super.init(model);
		last_run = World.getInstance().getWorldTime() - (2*period);
		if(model.getDeviceCasted("height_profiler") == null)
			model.defineDevice(new HeightProfiler(), "height_profiler");
		height_exporter.init(model);
		map_exporter.init(model);
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data){

	}

	/** Run method **/
	public void run(){
		HeightData height_data = model.<HeightProfiler>getDeviceCasted("height_profiler").automate();
		height_exporter.encodeHeight(height_data, World.getInstance().getWorldTime());
		map_exporter.encodeMap(height_data);
		map_exporter.finish();
		map_exporter.incrementFilepath();
		map_exporter.refresh();
	}

	public void finish(){
		height_exporter.finish();
		map_exporter.finish();
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}