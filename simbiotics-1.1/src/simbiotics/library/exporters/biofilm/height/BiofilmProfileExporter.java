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

package simbiotics.library.exporters.biofilm.height;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.core.model.World;
import simbiotics.library.devices.biofilm_height.BiofilmHeight;
import simbiotics.library.devices.biofilm_height.HeightData;
import simbiotics.core.engine.Constants;
import simbiotics.utils.json.JSONObject;

public class BiofilmProfileExporter extends Exporter {

	public BiofilmHeightExporter height_exporter;
	public BiofilmHeightMapExporter map_exporter;

	/** Constructors and copy **/
	public BiofilmProfileExporter(){
		super();
		height_exporter = new BiofilmHeightExporter();
		map_exporter = new BiofilmHeightMapExporter();
	}
	public BiofilmProfileExporter(String file, double period){
        super(file);
		setPeriod(period);
		height_exporter = new BiofilmHeightExporter(file, period);
		map_exporter = new BiofilmHeightMapExporter(file, period);
	}
	public BiofilmProfileExporter getCopy(){
		return new BiofilmProfileExporter(file_path, period);
	}

	/** Initialise the OD600 exporter for a given model **/
	public void init(Model model){
		super.init(model);
		last_run = World.getInstance().getWorldTime() - (2*period);
		if(model.getDeviceCasted("biofilm_height") == null)
			model.defineDevice(new BiofilmHeight(), "biofilm_height");
		height_exporter.init(model);
		map_exporter.init(model);
	}

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data){
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
		height_exporter.parseJSONParameters(exporters_data);
		height_exporter.setExporterId(exporters_data.has("exporter_id") ? exporters_data.get("exporter_id") + "_height" : "biofilm_height");
		map_exporter.parseJSONParameters(exporters_data);
		map_exporter.setExporterId(exporters_data.has("exporter_id") ? exporters_data.get("exporter_id") + "_map" : "biofilm_height_map");
	}

	/** Run method **/
	public void run(){
		HeightData height_data = model.<BiofilmHeight>getDeviceCasted("biofilm_height").automate();
		height_exporter.encodeHeight(height_data, World.getInstance().getWorldTime());
		map_exporter.encodeMap(height_data);
		map_exporter.finish();
		map_exporter.incrementFilepath();
		map_exporter.refresh();
	}

	public void finish(){
		height_exporter.finish();
		map_exporter.finish();
	}

	/** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
}