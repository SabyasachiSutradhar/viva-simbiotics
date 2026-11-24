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

package simbiotics.library.loader.parsers;

import com.owlike.genson.Genson;
import simbiotics.utils.tools.ConfigTemplate;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.loader.Loader;
import simbiotics.utils.files.FileManager;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Created by jonny on 03/11/15.
 */
public class ConfigParser {

    /** Parse a simbiotics model file into model data **/
    public SimbioticsConfig parseConfig(String file_name) throws NoSuchFieldException, IllegalAccessException{

        /* Print current working directory */
        Path currentRelativePath = Paths.get("");
        String absolute_path = currentRelativePath.toAbsolutePath().toString();
        System.out.println("ConfigParser: Current dir: " + absolute_path);
        System.out.println("ConfigParser: Loading: " + file_name);

        /* Create the JSON file object by reading in a .simbiotics.utils.json file */
        if(!FileManager.fileExists(file_name)){
            System.out.println("ConfigParser: Warning! Can not access default.json, presuming the user has passed the configuration file via a command line argument.");
            return null;
        }

        InputStream is = null;
        try{
            is = new FileInputStream(file_name);
        }catch(FileNotFoundException e){
            e.printStackTrace();
        }

        SimbioticsConfig config = new SimbioticsConfig(new Genson().deserialize(is, ConfigTemplate.class));
        if(config == null)
            System.out.println("ConfigParser.parseConfig() : Error! generated config object is null");
        else
            System.out.println("ConfigParser: ...Successfully parsed config file!\n");

        inferLaunchMode();

        return config;
    }

    /** Infer the launch mode of Simbiotics from the configuration model file type
     *
     * @return The string representation of the launch mode
     */
    public static String inferLaunchMode(){
        String model_file = SimbioticsConfig.model_file;

        for(Map.Entry<String, String> launch_mode : Loader.launch_modes.entrySet())
            if(model_file.contains(launch_mode.getKey()))
                return launch_mode.getValue();
        return "java";
    }

    /** Read in a .simbiotics.utils.json file to a string **/
    public static String readInJSON(String file_name){
        String text = "";

        try{
            text = new String(Files.readAllBytes(Paths.get(file_name)), StandardCharsets.UTF_8);
        }catch(IOException e){
            e.printStackTrace();
        }

        return text;
    }

}
