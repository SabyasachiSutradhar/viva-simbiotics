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

package simbiotics.library.models.autocatalytic_sets.RAFs;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;

import java.util.ArrayList;
import java.util.HashMap;

public class CompartmentCounterExporter extends Exporter {

	ArrayList<String> compartments = new ArrayList<>();

	public CompartmentCounterExporter(){
        setExporterType("compartment_counter");}
	public CompartmentCounterExporter(double period){
		super();
		setPeriod(period);
		setExporterType("compartment_counter");
	}
	public CompartmentCounterExporter(String file, double period){
		this(file, period, 0);
	}
	public CompartmentCounterExporter(String file, double period, double start_time){
		super(file);
		setPeriod(period);
		setStartTime(start_time);
        setExporterType("compartment_counter");
	}

	public void init(Model model){
		super.init(model);

		compartments.add("BLACK");
		compartments.add("YELLOW");
		compartments.add("RED");
		compartments.add("BLUE");
		compartments.add("GREEN");
		compartments.add("PURPLE");
		compartments.add("WHITE");

		for(String compartment_id : compartments)
			print(compartment_id);
		println();
	}

	/** Run method **/
	public void run(){
		HashMap<String, Integer> compartment_count = new HashMap<>();

		for(String compartment_id : compartments)
			compartment_count.put(compartment_id, 0);

		for(iAgent cell : World.getInstance().getCellList()){
			RAFReporter reporter = (RAFReporter) cell.getCellModule("raf_reporter");
			compartment_count.put(reporter.state, compartment_count.get(reporter.state) + 1);
		}

		for(String compartment_id : compartments)
			print(String.valueOf(compartment_count.get(compartment_id)));
		println();
	}

	/** Get a copy **/
	public CompartmentCounterExporter getCopy(){
		return new CompartmentCounterExporter(file_path, period);
	}

	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }

}