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
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;

public class PressureExporter extends Exporter {

	/** Constructor **/
	public PressureExporter(){
		super();
        setExporterType("pressure");
	}
	public PressureExporter(String file, double period){
		super(file);
        setPeriod(period);
        setExporterType("pressure");
	}

	/** Initialise the bond exporter **/
	public void init(Model model){
		super.init(model);
		print("time");
		print("cells");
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

		// get the world and cell list
		World world = World.getInstance();
		ArrayList<iAgent> cells = world.getCellList();

		// write the world time and number of cells
		print(String.valueOf(world.getWorldTime()));
		print(String.valueOf(cells.size()));

		// characterise the cells pressure sensing
		HashMap<Integer, Integer> pressure_map = characteriseCellsPressure(cells);

		// for each of the potential pressure values,
		int max = 15;
		for(int i = 0; i < max; i++)
			print(String.valueOf(process(pressure_map.get(i))));
		println(String.valueOf(process(pressure_map.get(max))));
	}

	/** Function to characterise the pressure sensed by a population of cells **/
	public HashMap<Integer, Integer> characteriseCellsPressure(ArrayList<iAgent> cells){
		HashMap<Integer, Integer> pressure_map = new HashMap<>();
		for(iAgent cell : cells){
			double pressure = cell.getBody().getPressure();

			int exisitng_occurance = 0;
			if(pressure_map.containsKey(pressure))
				exisitng_occurance = pressure_map.get(pressure);

			int occurance = exisitng_occurance > 0 ? exisitng_occurance + 1 : 1;
			pressure_map.put((int)pressure, occurance);
		}
		return pressure_map;
	}

	public int process(Integer value){
		if(value == null) value = 0;
		return value;
	}

	/** Get a copy **/
	public PressureExporter getCopy(){
		return new PressureExporter(file_path, period);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}