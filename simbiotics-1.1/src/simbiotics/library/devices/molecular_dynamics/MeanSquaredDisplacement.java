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

package simbiotics.library.devices.molecular_dynamics;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Device;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import cx3dp.utilities.Matrix;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;

/**
 * Created by jonny on 24/11/15.
 */
public class MeanSquaredDisplacement extends Device {
    protected ArrayList<iAgent> tracked_cells = new ArrayList<>();;
    protected ArrayList<double[]> tracked_cells_origin = new ArrayList<>();
    protected ArrayList<double[]> tracked_cells_previous = new ArrayList<>();
    protected double[] max;
    protected ArrayList<String> names_to_track;

    /** Constructor(s) **/
    public MeanSquaredDisplacement(){
        super("msd");
    }
    public MeanSquaredDisplacement getCopy(){
        return new MeanSquaredDisplacement();
    }

    /** Run the mean squared displacement measurement **/
    public void init(Model model){

        max = World.getInstance().getMaxBounds();

        // track the cells which will be measured
        tracked_cells.clear();
        tracked_cells_origin.clear();
        for(iAgent c: World.getInstance().getCellList()){
            if(names_to_track != null){
                if(names_to_track.size() > 0){
                    for(String a_tracked_cell_name : names_to_track){
                        for(Map.Entry<String, iAgent> named_cell_entry : World.getInstance().tracked_cells.entrySet()){
                            if(named_cell_entry.getKey().equals(a_tracked_cell_name)){
                                iAgent a_cell = named_cell_entry.getValue();
                                tracked_cells.add(a_cell);
                                tracked_cells_origin.add(a_cell.getBody().getMassLocation().clone());
                                tracked_cells_previous.add(a_cell.getBody().getMassLocation().clone());
                                break;
                            }
                        }
                    }
                }
                continue;
            }
            tracked_cells.add(c);
            tracked_cells_origin.add(c.getBody().getMassLocation().clone());
            tracked_cells_previous.add(c.getBody().getMassLocation().clone());
        }
    }

    /** Calculate the mean squared displacement based on the cells starting and current positions **/
    public double automate(){
        double total_displacement = 0;
        double[] displacement;

        // calculate store of the displacement vectors
        for(int i = 0; i < tracked_cells.size(); i++){
            iAgent c = tracked_cells.get(i);
            double[] position = calculateAbsolutePosition(c.getBody().getMassLocation().clone(), c.getBody().getWrapped());

            // get the line between current position and origin
            displacement = Matrix.subtract(tracked_cells_origin.get(i), position);
            total_displacement += Matrix.dot(displacement, displacement);
        }
        // store the calculated mean squared displacement
        return total_displacement / tracked_cells.size();
    }

    /** Calculate the absolute position of a cell, given its current position and wrap array **/
    public double[] calculateAbsolutePosition(double[] position, int[] wrap){
        for(int j = 0; j < wrap.length; j++){
            if(wrap[j] == 0)
                continue;
            if(wrap[j] > 0)
                position[j] = ((wrap[j] + 1) * 2 * max[j]) - Math.abs(position[j]);
            else
                position[j] = ((wrap[j] - 1) * 2 * max[j]) + Math.abs(position[j]);
        }
        return position;
    }

    public double automateWithPrevious(){
        double total_displacement = 0;
        double total_displacement_previous = 0;
        double[] displacement;
        double[] displacement_previous;

        // calculate store of the displacement vectors
        for(int i = 0; i < tracked_cells.size(); i++){
            iAgent c = tracked_cells.get(i);
            double[] position = c.getBody().getMassLocation().clone();

            int[] wrap = c.getBody().getWrapped();
            for(int j = 0; j < wrap.length; j++)
                position[j] += wrap[j] * max[j];

            displacement = Matrix.subtract(tracked_cells_origin.get(i), position);
            displacement_previous = Matrix.subtract(tracked_cells_previous.get(i), position);
            total_displacement += Matrix.dot(displacement, displacement);
            total_displacement_previous += Matrix.dot(displacement_previous, displacement_previous);
            tracked_cells_previous.set(i, position);
        }

        System.out.println("MeanSquaredDisplacement.automateWithPrevious(): " + total_displacement_previous / tracked_cells.size());

        // store the calculated mean squared displacement
        return total_displacement / tracked_cells.size();
    }

    public void addNamedCellToTrack(String cell_name){
        if(names_to_track == null)
            names_to_track = new ArrayList<>();
        names_to_track.add(cell_name);
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{

        // deserialize Device
        super.deserialize(is);

        // deserialize the tracked cells
        int tracked_cells_size = is.readInt();
        tracked_cells = new ArrayList<>(tracked_cells_size);
        for(int i = 0; i < tracked_cells_size; i++)
            tracked_cells.add((iAgent)World.getInstance().getGeometry(is.readLong()).getAgent());

        // deserialize the tracked cells original positions
        tracked_cells_origin = new ArrayList<>(tracked_cells_size);
        for(int i = 0; i < tracked_cells_size; i++){
            double x_position = is.readDouble();
            double y_position = is.readDouble();
            double z_position = is.readDouble();
            tracked_cells_origin.add(new double[]{x_position, y_position, z_position});
        }
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {

        // serialize Device
        super.serialize(os);

        // serialize the tracked cells
        os.writeInt(tracked_cells.size());
        for(iAgent cell : tracked_cells)
            os.writeLong(cell.getBody().getSoNode().getID());

        // serialize the tracked cells original position
        for(double[] position : tracked_cells_origin){
            os.writeDouble(position[0]);
            os.writeDouble(position[1]);
            os.writeDouble(position[2]);
        }
    }
}
