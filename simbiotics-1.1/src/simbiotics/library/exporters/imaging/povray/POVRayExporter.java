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

package simbiotics.library.exporters.imaging.povray;

import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.core.model.Model;
import simbiotics.utils.files.FileManager;

import java.io.*;

public class POVRayExporter extends Exporter {

	private int image_count;
	private String original_filepath;
	private boolean export_periodically;

	/** Constructors and copy **/
	public POVRayExporter(){
		super();
		setExporterType("povray_imager");
	}
	public POVRayExporter(double period){
		super();
		setPeriod(period);
		setExporterType("povray_imager");
		setExportPeriodically(true);
	}
	public POVRayExporter(String file, double period){
		this(file, period, true);
		setExporterType("povray_imager");
	}
	public POVRayExporter(String file, double period, boolean export_periodically){
		super(file);
		setPeriod(period);
		setExportPeriodically(export_periodically);
		setExporterType("povray_imager");
	}
	public POVRayExporter getCopy(){
		return new POVRayExporter(file_path, period);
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
		file_path = original_filepath + (image_count++) + "_";
		refresh();
	}

	public void refresh(){
		try{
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
		println("#include \"colors.inc\"");
		println();
		println("camera {");
		println(" location <0,0,-100>");
		println(" look_at <0,0,0>");
		println("}");
		ThreadHandler.setPause(true);

		for(iAgent cell: World.getInstance().getCellList()){
			if(cell.getBody().getBodyType().equals("extended"))
				continue;

			println(createPOVRaySphere(cell));

		}

		ThreadHandler.setPause(false);
	}
	public String createPOVRaySphere(iAgent cell){
		double[] position = cell.getGeometry().getMassLocation();
		double radius = cell.getGeometry().getRadius();

		String povray_defintion = "";
		povray_defintion += "sphere {\n";
		povray_defintion += " <"+position[0]+","+position[1]+","+position[2]+">, "+radius+"\n";
		povray_defintion += " pigment { Red }\n";
		povray_defintion += "}\n";

		return povray_defintion;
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



