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

package simbiotics.library.exporters.sampler;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iSample;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

public class Sampler extends Exporter {

	// list of samples to export
	public ArrayList<iSample> samples = new ArrayList<>();

	/** Constructors and copy **/
	public Sampler(){
		super();
        setExporterType("sampler");
        setExporterId("sampler");
	}
	public Sampler(double period){
		super();
		setPeriod(period);
		setExporterType("sampler");
	}
	public Sampler(String file, double period){
		super(file);
		setPeriod(period);
        setExporterType("sampler");
	}
	public Sampler getCopy(){
		Sampler sampler = new Sampler(file_path, period);
		sampler.exporter_id = exporter_id;
		sampler.file_extension = file_extension;
		for(iSample sample : samples)
			sampler.addSample(sample);
		return sampler;
	}

	public void addSample(iSample sample){
		if(samples == null)
			samples = new ArrayList<>();
		samples.add(sample);
	}
	public void addSample(iSample sample, String title){
		if(samples == null)
			samples = new ArrayList<>();
		samples.add(sample);
		sample.setTitle(title);
	}

	/** Initialise the substance exporter for the given model **/
	public void init(Model model){
		super.init(model);

		for(iSample sample : samples)
			print(sample.getTitle());
		println();
	}

	/** Run method **/
	public void run(){
		for(iSample sample : samples)
			print(String.valueOf(sample.takeSample()));
		println();
	}


	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }



	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException {
		super.deserialize(is);
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {
		super.serialize(os);
	}
}