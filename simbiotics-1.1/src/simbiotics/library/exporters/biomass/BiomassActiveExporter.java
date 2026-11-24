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

package simbiotics.library.exporters.biomass;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

public class BiomassActiveExporter extends Exporter {

	public BiomassActiveExporter(){}
	public BiomassActiveExporter(String file, double period){
		this(file, period, 0);
	}
	public BiomassActiveExporter(String file, double period, double start_time){
		super(file);
		setPeriod(period);
		setStartTime(start_time);
	}

	public void init(Model model){
		super.init(model);
		println("biomass");
		println("cells");
	}

	/** Run method **/
	public void run(){
		super.run();
		print(String.valueOf(getTotalActiveBiomass()));
		println(String.valueOf(World.getInstance().getCellList().size()));

	}

	public double getTotalActiveBiomass(){
		double total_biomass = 0;
		for(iAgent cell : World.getInstance().getCellList())
			total_biomass += cell.getVolumeOfActiveBiomass();
		return total_biomass;
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
		export_time = exporters_data.has("export_time") ? exporters_data.getDouble("export_time") : 0;
	}

	/** Get a copy **/
	public BiomassActiveExporter getCopy(){
		return new BiomassActiveExporter(file_path, period);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }

}