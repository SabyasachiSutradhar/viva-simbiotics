/*
 * Copyright (C) 2016-2017  Jonathan Naylor
 * School of Computing Science, Newcastle University
 *
 * This file is part of the Simbiotics simulation platform.
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details: http://www.gnu.org/licenses/gpl.html
 */

package simbiotics.utils.tools;

/**
 * Created by jonny on 14/05/17.
 */
public class ConfigTemplate {

    public double
            duration = 0;

    public int
            view_width = 1280,
            view_height = 800,
            node_depth = 0,
            slot_resolution = 20,
            partition_depth = 0,
            max_nodes_per_pm = 20000,
            balance_round = 300,
            complex_workers = 4,
            simple_workers = 1,
            verlet_update = 20;

    public String
            model_file = "simbiotics.examples.Model1_Aggregation",
            results_dir = "results/",
            launch_mode = "";

    public boolean
            profiling = false,
            parallel = true,
            gui = true,
            load_sbml = true;

    private int start, end;

    public int getStart(){
        return start;
    }
    public int getEnd(){
        return end;
    }
}
