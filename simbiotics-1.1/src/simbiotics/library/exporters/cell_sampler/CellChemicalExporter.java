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

package simbiotics.library.exporters.cell_sampler;

import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.utils.files.FileManager;
import simbiotics.utils.json.JSONObject;
import simbiotics.core.engine.Constants;

import java.io.*;

public class CellChemicalExporter extends Exporter {

	private int image_count;
	private String original_filepath;
    private boolean export_periodically;
    public String chemical_id;

	/** Constructors and copy **/
	public CellChemicalExporter(){
		super();
        setExporterType("positional_cell_chemical");
	}
    public CellChemicalExporter(double period){
        super();
        setPeriod(period);
        setExporterType("positional_cell_chemical");
        setExportPeriodically(true);
    }
    public CellChemicalExporter(double period, String chemical_id){
        super();
        this.chemical_id = chemical_id;
        setPeriod(period);
        setExporterType("positional_cell_chemical");
        setExportPeriodically(true);
    }
	public CellChemicalExporter(String file, double period){
		this(file, period, true);
        setExporterType("positional_cell_chemical");
	}
    public CellChemicalExporter(String file, double period, boolean export_periodically){
        super(file);
        setPeriod(period);
        setExportPeriodically(export_periodically);
        setExporterType("positional_cell_chemical");
    }
    public CellChemicalExporter getCopy(){
        CellChemicalExporter positional = new CellChemicalExporter(file_path, period);
        positional.chemical_id = chemical_id;
        return positional;
    }

    /** Initialise for a given model **/
	public void init(Model model){
		super.init(model);
        original_filepath = file_path;
        refresh();
    }

	/** Run method **/
	public void run(){
		if(!export_periodically)
			return;

        encodeImage();
        finish();
		//file_path = original_filepath + (image_count++) + "_";
		refresh();
	}

    public void refresh(){
        try{
            String file_name = file_path+exporter_id+"_"+World.getInstance().getWorldTime()+file_extension;
            FileManager.removeFileIfExists(file_name);
            System.out.println("- Exporting to: \t\t["+ file_name + "]");
            file_writer = new FileWriter(file_name);
            print_writer = new PrintWriter(file_writer);
        }catch(Exception e){
            System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
        }
    }

    public void encodeImage(){
        print("x");
        print("y");
        print("z");
        println("quantity");

        ThreadHandler.setPause(true);

        for(Geometry geometry: World.getInstance().getGeometryList()){
            iAgent cell = (iAgent) geometry.getAgent();

            double[] position = geometry.getMassLocation();
            double quantity = (double) cell.getState(chemical_id).getValue();
            print(String.valueOf(position[0]));
            print(String.valueOf(position[1]));
            print(String.valueOf(position[2]));
            println(String.valueOf(quantity));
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