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
import simbiotics.utils.json.JSONObject;

import java.io.FileWriter;
import java.io.IOException;

/**
 Created by jonny on 06/05/16. */
public class JSONExporter extends Exporter {

    protected JSONObject json_object;

    public JSONExporter(){
        super();
    }
    public JSONExporter(String filepath){
        super(filepath);
    }

    public void init(Model model){
        this.file_extension = ".simbiotics.utils.json";
        super.init(model);
        json_object = new JSONObject();
    }

    /** Finish the exporter **/
    public void finish(){
        try{
            file_writer = new FileWriter(file_path +exporter_id+file_extension);
            file_writer.write(json_object.toString());
            export();
        }catch(IOException e){
            e.printStackTrace();
        }
    }
}
