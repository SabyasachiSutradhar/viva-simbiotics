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

package simbiotics.library.exporters.aggregation;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.model.World;
import simbiotics.library.devices.measure.BondDetector;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

public class AggregateExporter extends Exporter {

	/** Constructor and copy **/
	public AggregateExporter(){
		super();
        setExporterType("aggregate");
	}
	public AggregateExporter(double period){
		super();
		setPeriod(period);
		setExporterType("aggregate");
	}
	public AggregateExporter(String file, double period){
		super(file);
		setPeriod(period);
        setExporterType("aggregate");
	}
	public AggregateExporter getCopy(){
		return new AggregateExporter(file_path, period);
	}

	/** Initialise the bond exporter **/
	public void init(Model model){
		super.init(model);
		print("time");
		print("0");
		print("1");
		print("2");
		print("3");
		print("4");
		print("5");
		print("6");
		print("7");
		print("8");
		print("9");
		print("10");
		print("11");
		print("12");
		print("13");
		print("14");
		println("15");
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/** Run method **/
	public void run(){
		BondDetector.count(World.getInstance().getCellList());
		print(String.valueOf(World.getInstance().getWorldTime()));

		int max = 15;
		for(int i = 0; i < max; i++)
			print(String.valueOf(process(BondDetector.aggregate_sizes.get(i))));
		println(String.valueOf(process(BondDetector.aggregate_sizes.get(max))));
	}

	public int process(Integer value){
		if(value == null) value = 0;
		return value;
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}