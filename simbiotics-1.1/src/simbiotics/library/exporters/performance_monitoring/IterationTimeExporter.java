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

package simbiotics.library.exporters.performance_monitoring;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.engine.Constants;
import simbiotics.utils.resolvers.PerformanceMonitor;
import simbiotics.utils.json.JSONObject;

public class IterationTimeExporter extends Exporter {

	/** Constructor **/
	public IterationTimeExporter(){
		super();
        setExporterType("iteration_time");
	}
	public IterationTimeExporter(String file, double period){
		super(file);
        setPeriod(period);
        setExporterType("iteration_time");
	}

	public void init(Model model){
		super.init(model);
		println("time");
	}

	/** Run method **/
	public void run(){
		long t = PerformanceMonitor.getRunTimeMilliOf("iteration");
		println(String.valueOf(t));
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/** Get a copy **/
	public IterationTimeExporter getCopy(){
		return new IterationTimeExporter(file_path, period);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}