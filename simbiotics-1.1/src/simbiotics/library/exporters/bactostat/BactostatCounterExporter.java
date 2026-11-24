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

package simbiotics.library.exporters.bactostat;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.model.World;
import simbiotics.library.boundaries.CyclicalCountingBoundary;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

public class BactostatCounterExporter extends Exporter {

	/** Constructors and copy **/
	public BactostatCounterExporter(){
		super();
        setExporterType("od600");
	}
	public BactostatCounterExporter(String file, double period){
        super(file);
		setPeriod(period);
        setExporterType("od600");
	}
	public BactostatCounterExporter getCopy(){
		return new BactostatCounterExporter(file_path, period);
	}

	/** Initialise the OD600 exporter for a given model **/
	public void init(Model model){
		super.init(model);
		print("time");
		print("population");
		print("volume");
		print("average");
		print("x_min");
		print("x_max");
		print("y_min");
		print("y_max");
		print("z_min");
		println("z_max");
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
	}

	/** Run method **/
	public void run(){
		CyclicalCountingBoundary x_boundary_min = (CyclicalCountingBoundary)World.getInstance().getBoundaryCondition(Axis.X.ordinal(), AxisFace.MIN.ordinal());
		CyclicalCountingBoundary x_boundary_max = (CyclicalCountingBoundary)World.getInstance().getBoundaryCondition(Axis.X.ordinal(), AxisFace.MAX.ordinal());
		CyclicalCountingBoundary y_boundary_min = (CyclicalCountingBoundary)World.getInstance().getBoundaryCondition(Axis.Y.ordinal(), AxisFace.MIN.ordinal());
		CyclicalCountingBoundary y_boundary_max = (CyclicalCountingBoundary)World.getInstance().getBoundaryCondition(Axis.Y.ordinal(), AxisFace.MAX.ordinal());
		CyclicalCountingBoundary z_boundary_min = (CyclicalCountingBoundary)World.getInstance().getBoundaryCondition(Axis.Z.ordinal(), AxisFace.MIN.ordinal());
		CyclicalCountingBoundary z_boundary_max = (CyclicalCountingBoundary)World.getInstance().getBoundaryCondition(Axis.Z.ordinal(), AxisFace.MAX.ordinal());

		print(String.valueOf(World.getInstance().getWorldTime()));
		print(String.valueOf(World.getInstance().getGeometryList().size()));
		print(String.valueOf(World.getInstance().getWorldVolumeInLitres()));

		print(String.valueOf(calculateAverage(x_boundary_min, x_boundary_max, y_boundary_min, y_boundary_max, z_boundary_min, z_boundary_max)));
		print(String.valueOf(x_boundary_min.escapees));
		print(String.valueOf(x_boundary_max.escapees));
		print(String.valueOf(y_boundary_min.escapees));
		print(String.valueOf(y_boundary_max.escapees));
		print(String.valueOf(z_boundary_min.escapees));
		println(String.valueOf(z_boundary_max.escapees));
	}

	public double calculateAverage(CyclicalCountingBoundary... boundaries){
		double total = 0;

		for(CyclicalCountingBoundary boundary : boundaries)
			total += boundary.escapees;

		return total / (boundaries.length * 2);
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}