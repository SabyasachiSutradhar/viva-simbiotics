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
import simbiotics.core.model.World;
import simbiotics.library.devices.measure.BondDetector;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

public class InteractionExporter extends Exporter {

	/** Constructor **/
	public InteractionExporter(){
		super();
        setExporterType("bonds");
	}
	public InteractionExporter(double period){
		super();
		setPeriod(period);
		setExporterType("bonds");
	}
	public InteractionExporter(String file, double period){
		super(file);
		setPeriod(period);
        setExporterType("bonds");
	}
	public InteractionExporter(String file, double period, double export_time){
		super(file);
		setPeriod(period);
		setExportTime(export_time);
        setExporterType("bonds");
	}

	/** Initialise the bond exporter **/
	public void init(Model model){
		super.init(model);
		print("time");
		print("k");
		print("cells");
		print("d_cells");
		print("unbonded");
		print("d_unbonded");
		print("bonded");
		print("d_bonded");
		print("sessile");
		print("d_sessile");
		print("nonsessile");
		print("d_nonsessile");
		print("bonds");
		print("d_bonds");
		print("formed");
		print("d_formed");
		print("broken");
		print("d_broken");
		print("avg_bonds_per_cell");
		print("avg_bonds_per_bonded_cell");
		println("avg_bonds_per_sessile_cell");
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
		export_time = exporters_data.has("export_time") ? exporters_data.getDouble("export_time") : 0;
	}

	/** Run method **/
	public void run(){
		BondDetector.count(World.getInstance().getCellList());
		print(String.valueOf(World.getInstance().getWorldTime()));
		print(String.valueOf(BondDetector.calculateK()));
		print(String.valueOf(BondDetector.num_of_cells));
		print(String.valueOf(BondDetector.getDeltaCells()));
		print(String.valueOf(BondDetector.num_of_unbonded));
		print(String.valueOf(BondDetector.getDeltaUnbonded()));
		print(String.valueOf(BondDetector.num_of_bonded));
		print(String.valueOf(BondDetector.getDeltaBonded()));
		print(String.valueOf(BondDetector.num_of_sessile));
		print(String.valueOf(BondDetector.getDeltaSessile()));
		print(String.valueOf(BondDetector.num_of_nonsessile));
		print(String.valueOf(BondDetector.getDeltaNonsessile()));
		print(String.valueOf(BondDetector.bonds_current));
		print(String.valueOf(BondDetector.getDeltaCurrent()));
		print(String.valueOf(BondDetector.bonds_formed));
		print(String.valueOf(BondDetector.getDeltaFormed()));
		print(String.valueOf(BondDetector.bonds_broken));
		print(String.valueOf(BondDetector.getDeltaBroken()));
		print(String.valueOf(BondDetector.getAverageBondsPerCell()));
		print(String.valueOf(BondDetector.getAverageBondsPerBondedCell()));
		println(String.valueOf(BondDetector.getAverageBondsPerSessileCell()));
		BondDetector.step();
	}

	/** Get a copy **/
	public InteractionExporter getCopy(){
		return new InteractionExporter(file_path, period, export_time);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}