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

package simbiotics.library.exporters.optical_density;

import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.devices.optical_density.Spectrophotometer;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

public class OD600Exporter extends Exporter {

	public Spectrophotometer spectrophotometer;

	/** Constructors and copy **/
	public OD600Exporter(){
		super();
		setExporterType("od600");
	}
	public OD600Exporter(double period){
		super();
		setPeriod(period);
		setExporterType("od600");
	}
	public OD600Exporter(String file, double period){
        super(file);
		setPeriod(period);
        setExporterType("od600");
	}
	public OD600Exporter getCopy(){
		return new OD600Exporter(file_path, period);
	}

	/** Initialise the OD600 exporter for a given model **/
	public void init(Model model){
		super.init(model);
		print("od");
		println("cells");
		if(spectrophotometer == null)
			spectrophotometer = model.getDeviceCasted("spectrophotometer");
			if(spectrophotometer == null)
				model.defineDevice(spectrophotometer = new Spectrophotometer(), "spectrophotometer");
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/** Run method **/
	public void run(){
		print(String.valueOf(spectrophotometer.automate()));
		println(String.valueOf(World.getInstance().getCellList().size()));
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}