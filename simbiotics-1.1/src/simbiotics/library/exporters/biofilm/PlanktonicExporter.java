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

package simbiotics.library.exporters.biofilm;

import simbiotics.plugs.base.Exporter;
import simbiotics.core.model.World;
import simbiotics.library.devices.measure.BondDetector;

public class PlanktonicExporter extends Exporter {

	/** Constructor **/
	public PlanktonicExporter(String file, double period){
		super(file);
		setPeriod(period);
	}

	/** Run method **/
	public void run(){
		print(String.valueOf(World.getInstance().getWorldTime()));
		print(String.valueOf(BondDetector.num_of_cells));
		print(String.valueOf(BondDetector.getDeltaCells()));
		print(String.valueOf(BondDetector.num_of_unbonded));
		print(String.valueOf(BondDetector.getDeltaUnbonded()));
		print(String.valueOf(BondDetector.num_of_bonded));
		println(String.valueOf(BondDetector.getDeltaBonded()));
		BondDetector.step();
	}

	/** Get a copy **/
	public PlanktonicExporter getCopy(){
		return new PlanktonicExporter(file_path, period);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}