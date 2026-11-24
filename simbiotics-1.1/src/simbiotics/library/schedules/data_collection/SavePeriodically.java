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

package simbiotics.library.schedules.data_collection;

import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.library.schedules.Schedule;

import java.io.DataInputStream;
import java.io.DataOutputStream;

/**
 * Created by jonny on 26/04/16.
 */
public class SavePeriodically  extends Schedule {

    public String file_path = "/home/jonny/bioform.ser";

    public SavePeriodically(){
        super("save_periodically", true);
    }
    public SavePeriodically(String file_path, double period){
        this();
        this.file_path = file_path;
        this.period = period;
    }
    public SavePeriodically getCopy(){
        return new SavePeriodically(file_path, period);
    }

   /* @Override
    public void parseJSONParameters(JSONObject auxiliary_data){
        period = auxiliary_data.has("period") ? auxiliary_data.getDouble("period") : 300;
        file_path = auxiliary_data.has("file_name") ? auxiliary_data.getString("file_name") : "/home/jonny/bioform.ser";

        // if no filepath is defined, then use the default results path
        if(file_path.equals("")){
            file_path = "../" + SimbioticsConfig.results_dir;
            return;
        }

        // if file path is relative (starting with .. or .) or is defined (starts with a /)
        if(file_path.charAt(0) == '.' || file_path.charAt(0) == '/')
            return;

        // then the exporter file path is that of the default results path
        file_path = "../" + SimbioticsConfig.results_dir + file_path;
    }*/

    public void run(){
        double time = World.getInstance().getWorldTime();
        if(time < (last_run + period)) return;
        last_run = time;
        String[] model_tokens = SimbioticsConfig.model_file.split("/");
        String model_name = model_tokens[model_tokens.length-1];
        model_tokens = model_name.split("\\.");
        model_name = model_tokens[0];
        Simbiotics.saveSerial(file_path + "bioform_" + model_name + "_" + (int) (Math.floor(time)) + ".ser");
    }

    public static void main(String[] args){
        SavePeriodically sp = new SavePeriodically();
        sp.run();
    }
    public void init(Model model){

    }

    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }
}
