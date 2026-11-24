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

package simbiotics.core.engine;

import simbiotics.utils.tools.ConfigTemplate;

import java.lang.reflect.Field;

/**
 * Created by jonny on 28/10/15.
 */
public class SimbioticsConfig {
    public static double
            duration            = 0;

    public static int
            view_width          = 1620,
            view_height         = 800,

            buffer_size         = 1024 * 1024 * 10,
            partition_depth     = 0,
            node_depth          = 0,
            slot_resolution     = 1,
            min_slot_size       = 10,
            global_min          = 100,
            max_nodes_per_pm    = 15000,
            save_round          = 1000,
            balance_round       = 300, //60
            verlet_update       = 30,
            complex_workers     = 4,
            simple_workers      = 1;

    public static String
            config_file         = "examples/configs/default.json",
            model_file          = "",
            launch_mode         = "",
            results_dir         = "results/",
            parameters          = "",
            scheduler           = "multi_thread";

   public static boolean
            profiling           = false,
            parallel            = true,
            gui                 = true,
            export_silently     = true,
            load_sbml           = true;

    public static boolean extracellular_diffusion = false;

    public SimbioticsConfig(){}
    public SimbioticsConfig(ConfigTemplate config_data){
        update(config_data);
    }

    public void update(ConfigTemplate config_data){
        SimbioticsConfig.results_dir = config_data.results_dir;
        SimbioticsConfig.duration = config_data.duration;
        SimbioticsConfig.view_width = config_data.view_width;
        SimbioticsConfig.view_height = config_data.view_height;
        SimbioticsConfig.node_depth = config_data.node_depth;
        SimbioticsConfig.max_nodes_per_pm = config_data.max_nodes_per_pm;
        SimbioticsConfig.balance_round = config_data.balance_round;
        SimbioticsConfig.verlet_update = config_data.verlet_update;
        SimbioticsConfig.partition_depth = config_data.partition_depth;
        SimbioticsConfig.complex_workers = config_data.complex_workers;
        SimbioticsConfig.simple_workers = config_data.simple_workers;
        SimbioticsConfig.model_file = config_data.model_file;
        SimbioticsConfig.results_dir = config_data.results_dir;
        SimbioticsConfig.profiling = config_data.profiling;
        SimbioticsConfig.parallel = config_data.parallel;
        SimbioticsConfig.gui = config_data.gui;
        SimbioticsConfig.load_sbml = config_data.load_sbml;
        SimbioticsConfig.launch_mode = config_data.launch_mode;

    }

    public String toString(){
        String string = "\n--[Simbiotics configuration settings]--\n";
        for(Field field : this.getClass().getFields()){
            try{
                string += field.getName() + " = " + field.get(this) + "\n";
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }
        string += "\n---------------------------------------\n";
        return string;
    }

    public static String print(){
        String string = "\n--[Simbiotics configuration settings]--\n";
        for(Field field : SimbioticsConfig.class.getFields()){
            try{
                string += field.getName() + " = " + field.get(null) + "\n";
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }
        string += "\n---------------------------------------\n";
        return string;
    }
}
