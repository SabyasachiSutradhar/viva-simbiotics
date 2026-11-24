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

import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import simbiotics.plugs.base.Agent;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

public class CellVolumeExporter extends Exporter {

	private int image_count;
	private String original_filepath;
    private boolean export_periodically;

	/** Constructors and copy **/
	public CellVolumeExporter(){
		super();
        setExporterType("population_image");
	}
    public CellVolumeExporter(double period){
        super();
        setPeriod(period);
        setExporterType("population_image");
        setExportPeriodically(true);
    }
	public CellVolumeExporter(String file, double period){
		this(file, period, true);
        setExporterType("population_image");
	}
    public CellVolumeExporter(String file, double period, boolean export_periodically){
        super(file);
        setPeriod(period);
        setExportPeriodically(export_periodically);
        setExporterType("population_image");
    }
    public CellVolumeExporter getCopy(){
        return new CellVolumeExporter(file_path, period);
    }

    /** Initialise for a given model **/
	public void init(Model model){
		super.init(model);
		original_filepath = file_path;
	}

	/** Run method **/
	public void run(){
		if(!export_periodically)
			return;

        recordVolumes();
        finish();
		file_path = original_filepath + (image_count++) + "_";
		refresh();
	}

    public void refresh(){
        try{
            System.out.println("- Exporting to: \t\t["+ file_path +exporter_id+file_extension + "]");
            file_writer = new FileWriter(file_path+exporter_id+file_extension);
            print_writer = new PrintWriter(file_writer);
        }catch(Exception e){
            System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
        }
    }

    public void recordVolumes(){

        print("volume");
        println("frequency");

        HashMap<Double, Integer> volume_data = new HashMap<>();

        ThreadHandler.setPause(true);

        for(Agent agent: World.getInstance().getAgents()){
            String agent_type = agent.getType();
            String species = "";
            print(agent_type);

            if(agent_type.equals("cell")){
                iAgent cell = (iAgent)agent;
                species = cell.getAgentType();
            }else if(agent_type.equals("eps")){
                species = "eps";
            }

            double volume = agent.getBody().getVolume();

            if(!volume_data.containsKey(volume))
                volume_data.put(volume, 1);
            volume_data.put(volume, volume_data.get(volume) + 1);
        }

        for(Map.Entry<Double, Integer> volume_frequency : volume_data.entrySet()){
            print(String.valueOf(volume_frequency.getKey()));
            println(String.valueOf(volume_frequency.getValue()));
        }

        ThreadHandler.setPause(false);
    }

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		super.parseJSONParameters(exporters_data);
		period = exporters_data.has("period") ? exporters_data.getDouble("period") : Constants.get("TIME_STEP");
		export_time = exporters_data.has("export_time") ? exporters_data.getDouble("export_time") : 0;
	}

    /** Getters and setters **/
	public void setPeriod(double period){ this.period = period; }
	public double getPeriod(){ return period; }
    public void setExportPeriodically(boolean export_periodically){
        this.export_periodically = export_periodically;
    }
    public boolean getExportPeriodically(){
        return export_periodically;
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException {
        super.deserialize(is);
        image_count = is.readInt();
        original_filepath = is.readUTF();
        export_periodically = is.readBoolean();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
        os.writeInt(image_count);
        os.writeUTF(original_filepath);
        os.writeBoolean(export_periodically);
    }
}