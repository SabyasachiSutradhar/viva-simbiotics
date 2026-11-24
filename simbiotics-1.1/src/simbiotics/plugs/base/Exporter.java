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

package simbiotics.plugs.base;

import simbiotics.core.model.Model;
import simbiotics.plugs.interfaces.iExporter;
import simbiotics.core.model.World;
import simbiotics.core.engine.SimbioticsConfig;
import cx3dp.utilities.serialisation.CustomSerializable;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;
import simbiotics.utils.json.JSONObject;
import simbiotics.library.structures.Position;
import simbiotics.utils.files.FileManager;

import java.io.*;

public class Exporter implements iExporter, CustomSerializable {
	protected FileWriter file_writer;
	protected PrintWriter print_writer;

	@DomainBinding(target="exporters")
	public String exporter_id = "";

	@TypeBinding(type="exporters")
	public String exporter_type = "";
	public String file_path = "";
	public String file_extension = "";
	protected boolean writable;
	protected boolean time_stamp;

	protected Model model;
	protected double export_time;
	public double start_time = 0;
	protected boolean started;
	public double period = 1.0;
	protected double last_run;

	/** Constructors **/
	public Exporter(){
		this("");
	}
	public Exporter(String file_path){
		this(file_path, true);
	}
	public Exporter(String file_path, boolean writable){
		this.writable = writable;
		this.file_path = file_path;
		this.file_extension = ".csv";
		this.time_stamp = false;
	}
	public Exporter(String file_path, String exporter_id){
		this.writable = true;
		this.file_path = file_path;
		this.exporter_id = exporter_id;
		this.file_extension = ".csv";
		this.time_stamp = false;
	}
	public Exporter(String file_path, String file_extension, String exporter_id){
		this.writable = true;
		this.file_path = file_path;
		this.exporter_id = exporter_id;
		this.file_extension = file_extension;
		this.time_stamp = false;
	}

    /** Get a copy of this exporter **/
    public Exporter getCopy(){
        try{
			Exporter exporter = new Exporter(file_path, file_extension, exporter_id);
			exporter.period = period;
            return exporter;
        }catch(Exception e){
            System.out.println("Exporter.getCopy() - Error! Could only copy a blank exporter");
            return new Exporter();
        }
    }

	public void init(Model model){
		init(model, true);
	}

	public void init(Model model, boolean create_writers){
		double time = World.getInstance().getWorldTime();
		this.model = model;
		started = true;

		// resolve the file path (directory) for this exporter
		resolveFilePath();

		// create the directory if it doesn't exist
		FileManager.createDirectoryIfNonExistent(file_path);

		if(!hasExporterStarted(time)){
			started = false;
			return;
		}

		if(create_writers)
			createWriters();

		last_run = time - (2*period);
	}

	/**
	 * Create the file and print writers
	 */
	public void createWriters(){
		try{
			double time = World.getInstance().getWorldTime();
			System.out.println("- Exporting to: \t\t["+ file_path + exporter_id + (time_stamp ? time : "") + file_extension + "] (of type["+exporter_type+"])");
			file_writer = new FileWriter(file_path + exporter_id + (time_stamp ? time : "") + file_extension);
			print_writer = new PrintWriter(file_writer);
		}catch(Exception e){
			System.out.println("Exporter.init() - Error! Could not initialise '" + getExporterID() + "' - File invalid (please give path+name)");
		}
	}

	/**
	 * Execute the exporter - checks if it's time to update
	 */
	public void execute(){

		double time = World.getInstance().getWorldTime();
		if(time < (last_run + period))
			return;
		last_run = time;

		if(!hasExporterStarted(time))
			return;

		if(!started){
			started = true;
			init(World.getInstance().getModel());
		}

		run();
	}

	/**
	 * Run method
	 */
	public void run(){

	}

	public boolean hasExporterStarted(double current_time){
		return start_time <= current_time;
	}

	/** Print a string **/
	public void print(String str){
		if(!writable)
			return;
		print_writer.print(str);
		print_writer.print(",");
	}

	/** End the line **/
	public void println(){
		if(!writable) return;
		print_writer.println();
	}

	/** Print a string and end the line **/
	public void println(String str){
		if(!writable) return;
		print_writer.println(str);
	}

    /** Finish the exporter **/
    public void finish(){
		finish(false, SimbioticsConfig.export_silently);
	}
	public void finish(boolean close, boolean export_silently){
		try{
			export(close, export_silently);
		}catch(IOException e){
			e.printStackTrace();
		}
	}

	/** Export **/
	public void export() throws IOException {
		export(false);
	}

    /** Export **/
    public void export(boolean close) throws IOException {
		export(close, false);
    }
	/** Export **/
	public void export(boolean close, boolean export_silently) throws IOException {

		// if the file is not writable, exit
		if(!writable)
			return;

		// if the print writer is null, exit
		if(print_writer == null)
			return;

		// flush the output to the file
		file_writer.flush();
		print_writer.flush();

		// display the export information
		if(!export_silently)
			displayExportInformation();

		// if flag not to close print and file writer, exit
		if(!close)
			return;

		// close the print writer
		print_writer.close();

		// close the file writer
		file_writer.close();
	}

    /** Display the export information **/
    public void displayExportInformation(){
        System.out.println("- Exported: \t\t\t[" + file_path + exporter_id + file_extension + "]");
    }

	/** Parse JSON parameter_map **/
	public void parseJSONParameters(JSONObject exporters_data) {
		start_time = exporters_data.has("start_time") ? exporters_data.getDouble("start_time") : 0;
		export_time = exporters_data.has("export_time") ? exporters_data.getDouble("export_time") : 0;
		exporter_id = exporters_data.getString("exporter_id");
		file_path = exporters_data.getString("filepath");
		resolveFilePath();
	}

	public void resolveFilePath(){

		// if no filepath is defined, then use the default results path
		if(file_path.equals("")){
			file_path = SimbioticsConfig.results_dir;
			return;
		}

		// if file path is relative (starting with .. or .) or is defined (starts with a /)
		if(file_path.charAt(0) == '.' || file_path.charAt(0) == '/')
			return;

		// if the file path is already equal to the default results directory then do not change
		if(file_path.equals(SimbioticsConfig.results_dir))
			return;

		// then the exporter file path is that of the default results path
		file_path = SimbioticsConfig.results_dir + file_path;

	}

    /** Format double array **/
    public static String formatDoubleArray(double[] array){
        String formatted = "";
        for(double d: array)
            formatted += d + ", ";
        return formatted;
    }
	public static String formatDoubleArray(Double[] array){
		String formatted = "";
		for(double d: array)
			formatted += d + ", ";
		return formatted;
	}
	public static String formatDoubleArray(Position position){
		return position.getX() + ", " + position.getY() + ", " + position.getZ();
	}

    /** Format integer array **/
    public static String formatIntegerArray(int[] array){
        String formatted = "";
        for(int i: array)
			formatted += i + ", ";
        return formatted;
    }

	/** Getters and setters **/
	public void setExporterId(String exporter_id){
		this.exporter_id = exporter_id;
	}
	public void setModel(Model model){
		this.model = model;
	}
	public String getExporterID() {
		return exporter_id;
	}
	public void setExporterType(String exporter_type){
		this.exporter_type = exporter_type;
	}
	public String getExporterType(){
		return exporter_type;
	}
	public void setFilepath(String filepath){
		this.file_path = filepath;
	}
	public void setExportTime(double export_time){
		this.export_time = export_time;
	}
	public double getExportTime(){
		return export_time;
	}
	public void setStartTime(double start_time){
		this.start_time = start_time;
	}
	public double getStartTime(){
		return start_time;
	}
	public void setTimeStamp(boolean time_stamp){
		this.time_stamp = time_stamp;
	}

	////////////////////////////////////////////////////////////////////////
	////////////////	    Serialization         		////////////////////
	////////////////////////////////////////////////////////////////////////

	@Override
	public void deserialize(DataInputStream is) throws IOException {
		exporter_id = is.readUTF();
		exporter_type = is.readUTF();
		file_path = is.readUTF();
		file_extension = is.readUTF();
		start_time = is.readDouble();
		export_time = is.readDouble();
		started = is.readBoolean();
	}

	@Override
	public void serialize(DataOutputStream os) throws IOException {
		os.writeUTF(exporter_id);
		os.writeUTF(exporter_type);
		os.writeUTF(file_path);
		os.writeUTF(file_extension);
		os.writeDouble(start_time);
		os.writeDouble(export_time);
		os.writeBoolean(started);
	}

	public Model getModel(){
		return model;
	}

}