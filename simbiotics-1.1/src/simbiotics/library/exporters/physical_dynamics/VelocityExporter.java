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
import cx3dp.utilities.Matrix;
import simbiotics.utils.json.JSONObject;

import java.util.ArrayList;

public class VelocityExporter extends Exporter {

	/** Constructors and copy **/
	public VelocityExporter(){
        setExporterType("velocity");
	}
	public VelocityExporter(double period){
		super();
		setPeriod(period);
		setExporterType("velocity");
	}
	public VelocityExporter(String file, double period){
		super(file);
		setPeriod(period);
        setExporterType("velocity");
	}

	/** Initialise for a given model **/
	public void init(Model model){
		super.init(model);
		println("velocity");
	}

	/** Run method **/
	public void run(){
		println(String.valueOf(calculateAverageVelocity()));
	}

	/** Calculate the average velocity **/
	public double calculateAverageVelocity(){
		double total_velocity = 0;

		ArrayList<iAgent> cells = new ArrayList(World.getInstance().getCellList());
		for(iAgent cell : cells)
			total_velocity += Matrix.norm(cell.getBody().getVelocity());
		total_velocity /= cells.size();

		return total_velocity;
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/** Get a copy **/
	public VelocityExporter getCopy(){
		return new VelocityExporter(file_path, period);
	}

	/** Set and get period **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }

}