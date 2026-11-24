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

package simbiotics.library.exporters.imaging;

import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import cx3dp.simulation.SimulationState;
import simbiotics.plugs.base.Agent;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.core.model.Model;
import simbiotics.utils.files.FileManager;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.engine.Constants;

import java.awt.*;
import java.io.*;

public class GeometryImageExporter extends Exporter {

	private int image_count;
	private String original_filepath;
    private boolean export_periodically;

	/** Constructors and copy **/
	public GeometryImageExporter(){
		super();
        setExporterType("geometry_image");
	}
    public GeometryImageExporter(double period){
        super();
        setPeriod(period);
        setExporterType("geometry_image");
        setExportPeriodically(true);
    }
	public GeometryImageExporter(String file, double period){
		this(file, period, true);
        setExporterType("geometry_image");
	}
    public GeometryImageExporter(String file, double period, boolean export_periodically){
        super(file);
        setPeriod(period);
        setExportPeriodically(export_periodically);
        setExporterType("geometry_image");
    }
    public GeometryImageExporter getCopy(){
        return new GeometryImageExporter(file_path, period);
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

        encodeImage();
        finish();
		refresh();
	}

    public void refresh(){
        try{
            file_path = original_filepath + (image_count++) + "_";
            String file_name = file_path+exporter_id+file_extension;
            FileManager.removeFileIfExists(file_name);
            System.out.println("- Exporting to: \t\t["+ file_name + "]");
            file_writer = new FileWriter(file_name);
            print_writer = new PrintWriter(file_writer);
        }catch(Exception e){
            System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
        }
    }

    public void encodeImage(){
        println("world min:");
        print(String.valueOf(SimulationState.getLocal().min_boundary[0]));
        print(String.valueOf(SimulationState.getLocal().min_boundary[1]));
        println(String.valueOf(SimulationState.getLocal().min_boundary[2]));
        println("world max:");
        print(String.valueOf(SimulationState.getLocal().max_boundary[0]));
        print(String.valueOf(SimulationState.getLocal().max_boundary[1]));
        println(String.valueOf(SimulationState.getLocal().max_boundary[2]));
        println();
        print("geometry_type");
        print("geometry_id");
        print("agent_type");
        print("agent_id");
        print("cell_type");
        print("body_type");
        print("body_class");
        print("x");
        print("y");
        print("z");
        print("radius");
        print("r");
        print("g");
        print("b");
        print("a");
        print("pressure");
        print("neighbours");
        print("mass");
        println("bonds");

        ThreadHandler.setPause(true);

        for(Geometry geometry: World.getInstance().getGeometryList()){
            String geometry_type = geometry.getType();
            long geometry_id = geometry.getId();
            Agent agent = geometry.getAgent();
            String agent_type = agent.getType();
            String species = "";

            if(agent_type.equals("cell")){
                iAgent cell = (iAgent)agent;
                species = cell.getAgentType();
            }else if(agent_type.equals("eps")){
                species = "eps";
            }

            double[] position = geometry.getMassLocation();
            double radius = agent.getBody().getRadius();
            Color color = agent.getBody().getColor();

            print(geometry_type);
            print(String.valueOf(geometry_id));
            print(agent_type);
            print(String.valueOf(agent.getID()));
            print(species);
            print(agent.getBody().getBodyType());
            print(agent.getBody().getClass().getSimpleName());
            print(String.valueOf(position[0]));
            print(String.valueOf(position[1]));
            print(String.valueOf(position[2]));
            print(String.valueOf(radius));
			print(String.valueOf(color.getRed()));
			print(String.valueOf(color.getGreen()));
			print(String.valueOf(color.getBlue()));
            print(String.valueOf(color.getAlpha()));
            print(String.valueOf(agent.getBody().getPressure()));
            print(String.valueOf(geometry.getNeighboringPhysicalNodes().size()));
            print(String.valueOf(geometry.getMass()));
            println(String.valueOf(geometry.getPhysicalBonds().size()));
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