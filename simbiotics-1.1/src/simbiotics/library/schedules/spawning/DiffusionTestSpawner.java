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

package simbiotics.library.schedules.spawning;

import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.schedules.Schedule;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;

/**
 * Created by jonny on 26/04/16.
 */
public class DiffusionTestSpawner extends Schedule {

    String auxiliary_id;

    int sender_thickness = 6;

    double diameter = 2;
    double world_x = 400;
    double world_y = 10;
    double world_z = 400;
    double interval_x = 0;
    double interval_z = 0;
    double offset_x = 0;
    double offset_z = 0;

    double[] sender_min,
            sender_max;

    Model model;

    ArrayList<double[]> sender_positions = new ArrayList<>();

    public DiffusionTestSpawner(){
        super("diffusion_test_spawner", false);
    }
    public DiffusionTestSpawner getCopy(){
        return new DiffusionTestSpawner();
    }
    public void run(){

    }


    public void init(Model model){
        this.model = model;
        double width = World.getInstance().getGridCellSize(Axis.X);
        model.defineCellAtPosition("sender", new double[]{width/2, -world_y + (diameter/2), width/2});
    }
    public void defineIntervalsSmaller(){
        interval_x = World.getInstance().getGridCellSize(Axis.X);
        interval_z = World.getInstance().getGridCellSize(Axis.Z);
        offset_x = World.getInstance().getGridCellSize(Axis.X)/2;
        offset_z = World.getInstance().getGridCellSize(Axis.Z)/2;
        interval_x /= 2;
        interval_z /= 2;
    }

    public void defineSendersAtCircular(double center_x, double center_z, int thickness){
        double x = center_x - (offset_x/2) - ((thickness/2) * interval_x);
        double z = center_z - (offset_z/2) - ((thickness/2) * interval_z);
        double y = -world_y + diameter/2;

        sender_min = new double[]{x, z};
        sender_max = new double[]{x + (thickness * interval_x) - interval_x, z + (thickness * interval_z) - interval_z};

        int clipper = 0;

        for(double i = 0; i < thickness; i++){
            clipper++;
            boolean clip = false;

            if(clipper == 1 || clipper == thickness)
                clip = true;

            int clipper_inner = 0;

            for(double j = 0; j < thickness; j++){
                clipper_inner++;
                if(clip)
                    if(clipper_inner == 1 || clipper_inner == thickness)
                        continue;

                double[] position = new double[]{x + (i * interval_x), y, z + (j * interval_z)};

                sender_positions.add(position);
                model.defineCellAtPosition("sender", position);
            }
        }
    }

    public void definePulsers(){
        int x_factor = (int)(world_x / interval_x);
        int z_factor = (int)(world_z / interval_z);
        double start_x = -((x_factor - 1)* interval_x) - offset_x / 2;
        double start_z = -((z_factor - 1) * interval_z) - offset_z / 2;


        double y = -world_y + diameter/2;
        for(double z = start_z; z < world_z; z += interval_z){
            for(double x = start_x; x < world_x; x += interval_x){
                if(isASenderPosition(new double[]{x, y, z})) continue;
                model.defineCellAtPosition("receiver", new double[]{x, y, z});
            }
        }
    }

    public boolean isASenderPosition(double[] position){
        for(double[] sender_position : sender_positions)
            if(position[0] == sender_position[0] && position[1] == sender_position[1] && position[2] == sender_position[2])
                return true;
        return false;
    }

    @Override
    public void setScheduleID(String schedule_id){
        this.auxiliary_id = schedule_id;
    }

    public String getScheduleID(){
        return auxiliary_id;
    }

    @Override
    public boolean isPeriodic(){
        return false;
    }



    @Override
    public void deserialize(DataInputStream is){

    }

    @Override
    public void serialize(DataOutputStream os){

    }
}
