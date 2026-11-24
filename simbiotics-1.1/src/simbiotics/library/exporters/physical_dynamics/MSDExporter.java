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

package simbiotics.library.exporters.physical_dynamics;

import simbiotics.core.model.Model;
import simbiotics.library.devices.molecular_dynamics.MeanSquaredDisplacement;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

public class MSDExporter extends Exporter {

	public MSDExporter(){
        setExporterType("msd");}
	public MSDExporter(double period){
		super();
		setPeriod(period);
		setExporterType("msd");
	}
	public MSDExporter(String file, double period){
		this(file, period, 0);
	}
	public MSDExporter(String file, double period, double start_time){
		super(file);
		setPeriod(period);
		setStartTime(start_time);
        setExporterType("msd");
	}

	public void init(Model model){
		super.init(model);
		println("msd");
		if(model.getDevice("msd") == null)
			model.defineDevice(new MeanSquaredDisplacement(), "msd");
	}

	/** Run method **/
	public void run(){
		super.run();
		println(String.valueOf(model.<MeanSquaredDisplacement>getDeviceCasted("msd").automate()));

	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
		export_time = exporters_data.has("export_time") ? exporters_data.getDouble("export_time") : 0;
	}

	/** Get a copy **/
	public MSDExporter getCopy(){
		return new MSDExporter(file_path, period);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }

}