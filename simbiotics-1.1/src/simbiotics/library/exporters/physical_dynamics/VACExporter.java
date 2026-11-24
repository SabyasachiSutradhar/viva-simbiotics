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
import simbiotics.plugs.base.Exporter;
import simbiotics.library.devices.molecular_dynamics.VelocityAutoCorrelation;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

public class VACExporter extends Exporter {

	/** Constructors and copy **/
	public VACExporter(){
        setExporterType("vac");
	}
	public VACExporter(double period){
		super();
		setPeriod(period);
		setExporterType("vac");
	}
	public VACExporter(String file, double period){
		super(file);
		setPeriod(period);
        setExporterType("vac");
	}
	public VACExporter(String file, double period, double start_time){
		super(file);
		setPeriod(period);
		setStartTime(start_time);
        setExporterType("vac");
	}
	public VACExporter getCopy(){
		return new VACExporter(file_path, period);
	}

	public void init(Model model){
		super.init(model);
		println("vac");
		if(model.getDevice("vac") == null)
			model.defineDevice(new VelocityAutoCorrelation(), "vac");
		model.getDevice("vac").init(model);
	}

	/** Run method **/
	public void run(){
		super.run();
		VelocityAutoCorrelation vac = model.getDeviceCasted("vac");
		println(String.valueOf(vac.automate()));
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/** Set and get period **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }

}