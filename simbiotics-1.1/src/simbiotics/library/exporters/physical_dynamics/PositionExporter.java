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
import simbiotics.utils.constraints.iConstraint;

public class PositionExporter extends Exporter {


	private iConstraint constraint;

	/** Constructor **/
	public PositionExporter(){
		super();
	}
	public PositionExporter(String file, double period){
		super(file);
		setPeriod(period);
	}
	public PositionExporter(String file, double period, iConstraint constraint){
		super(file);
        setPeriod(period);
		this.constraint = constraint;
	}
	public PositionExporter getCopy(){
		return new PositionExporter(file_path, period, constraint);
	}

	/** Initialise the bond exporter **/
	public void init(Model model){
		super.init(model);
		print("x");
		print("y");
		println("z");
	}

	/** Run method **/
	public void run(){
		for(iAgent cell : World.getInstance().getCellList()){
			if(filterCell(cell))
				continue;
			double[] position = cell.getBody().getMassLocation();
			print(String.valueOf(position[0]));
			print(String.valueOf(position[1]));
			println(String.valueOf(position[2]));
		}
	}

	public boolean filterCell(iAgent cell){
		if(constraint == null)
			return true;
		return !constraint.parse(cell);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}