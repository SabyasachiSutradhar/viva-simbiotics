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
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.library.morphologies.CapsularBody;
import simbiotics.utils.files.FileManager;
import simbiotics.utils.tools.Cloner;

import java.io.*;
import java.util.HashMap;

public class CellOrientationExporter extends Exporter {

	private int image_count;
	private String original_filepath;
    private boolean export_periodically = true;
    public String chemical_id;

	/** Constructors and copy **/
	public CellOrientationExporter(){
		super("orientation");
	}
    public CellOrientationExporter(double period){
        this();
        setPeriod(period);
        setExportPeriodically(true);
    }
    public CellOrientationExporter(double period, String chemical_id){
        this();
        this.chemical_id = chemical_id;
        setPeriod(period);
        setExportPeriodically(true);
    }
	public CellOrientationExporter(String file, double period){
        this(file, period, true);
	}
    public CellOrientationExporter(String file, double period, boolean export_periodically){
        super(file);
        setExporterType("orientation");
        setPeriod(period);
        setExportPeriodically(export_periodically);
    }
    public Exporter getCopy(){
        CellOrientationExporter positional = new CellOrientationExporter(file_path, period);
        positional.chemical_id = chemical_id;
        positional.export_periodically = export_periodically;
        return Cloner.cloneExporter(positional, this);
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
        HashMap<Integer, Integer> results = new HashMap<>();
       /* for(int i = 0; i < 360; i++){
            print(String.valueOf(i));
            results.put(i, 0);
        }
        println();*/

        ThreadHandler.setPause(true);

        println("orientation");

        for(iAgent cell: World.getInstance().getCellList()){
            if(!(cell.getBody() instanceof CapsularBody))
                continue;
            CapsularBody body = (CapsularBody) cell.getBody();
            double x = body.getOrientation()[0];
            double z = body.getOrientation()[2];

            double orientation = Math.atan2(z, x) * 180/Math.PI;
            orientation += 179;
            int rounded = (int)Math.round(orientation);
            //results.put(rounded, results.get(rounded)+1);
            println(String.valueOf(rounded));
        }
       /* for(int i = 0; i < 360; i++){
            print(String.valueOf(results.get(i)));
        }*/
        ThreadHandler.setPause(false);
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