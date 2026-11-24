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
public class VelocityAutoCorrelation extends Device {
    protected ArrayList<double[]> tracked_cells_velocity = new ArrayList<>();
    protected ArrayList<iAgent> tracked_cells = new ArrayList<>();
    protected ArrayList<String> names_to_track;

    /** Constructor(s) **/
    public VelocityAutoCorrelation(){
        super("vac");
    }
    public VelocityAutoCorrelation getCopy(){
        return new VelocityAutoCorrelation();
    }

    /** Run the mean squared displacement measurement **/
    public void init(Model model){

        // track the cells which will be measured
        tracked_cells.clear();
        tracked_cells_velocity.clear();
        for(iAgent c: World.getInstance().getCellList()){
            if(names_to_track != null){
                if(names_to_track.size() > 0){
                    for(String a_tracked_cell_name : names_to_track){
                        for(Map.Entry<String, iAgent> named_cell_entry : World.getInstance().tracked_cells.entrySet()){
                            if(named_cell_entry.getKey().equals(a_tracked_cell_name)){
                                iAgent a_cell = named_cell_entry.getValue();
                                tracked_cells.add(a_cell);
                                tracked_cells_velocity.add(a_cell.getBody().getVelocity());
                                break;
                            }
                        }
                    }
                }
                continue;
            }
            tracked_cells.add(c);
            tracked_cells_velocity.add(c.getBody().getVelocity());
        }
    }

    /** Calculate the mean squared displacement based on the cells starting and current positions **/
    public double automate(){
        double VAF = 0;
        double[] velocity;

        // sum all of the VAFs for the tracked cells
        for(int i = 0; i < tracked_cells.size(); i++){
            double[] original_velocity = tracked_cells_velocity.get(i);
            iAgent c = tracked_cells.get(i);
            velocity = c.getBody().getVelocity();
            if(Matrix.norm(original_velocity) == 0)
                tracked_cells_velocity.set(i, velocity);
            VAF += Matrix.dot(tracked_cells_velocity.get(i), velocity);
        }

        return VAF / tracked_cells.size();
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
        tracked_cells_velocity = new ArrayList<>(tracked_cells_size);
        for(int i = 0; i < tracked_cells_size; i++){
            double x_velocity = is.readDouble();
            double y_velocity = is.readDouble();
            double z_velocity = is.readDouble();
            tracked_cells_velocity.add(new double[]{x_velocity, y_velocity, z_velocity});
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
        for(double[] velocity : tracked_cells_velocity){
            os.writeDouble(velocity[0]);
            os.writeDouble(velocity[1]);
            os.writeDouble(velocity[2]);
        }
    }
}
