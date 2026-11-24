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

public class AggregationExporter extends Exporter {

	/** Constructor **/
	public AggregationExporter(String file, double period){
		super(file);
		setPeriod(period);
		setExporterType("aggregate");
	}

	public void init(Model model){
		super.init(model);
		last_run = World.getInstance().getWorldTime() - (2*period);
	}

	/** Run method **/
	public void run(){
		print(String.valueOf(World.getInstance().getWorldTime()));
		print(String.valueOf(BondDetector.bonds_current));
		print(String.valueOf(BondDetector.getDeltaCurrent()));
		print(String.valueOf(BondDetector.bonds_formed));
		print(String.valueOf(BondDetector.getDeltaFormed()));
		print(String.valueOf(BondDetector.bonds_broken));
		println(String.valueOf(BondDetector.getDeltaBroken()));
		BondDetector.step();
	}

	/** Get a copy **/
	public AggregationExporter getCopy(){
		return new AggregationExporter(file_path, period);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}