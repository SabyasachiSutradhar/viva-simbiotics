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

package simbiotics.library.devices.chemicals;

import simbiotics.core.model.Model;
import simbiotics.plugs.base.Device;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.maths.Maths;

import java.util.ArrayList;

/**
 * Created by jonny on 12/07/15.
 */
public class Microsensor extends Device {
    public double radius = 0;
    public double resolution = 0;
    public double[] centre_point = Maths.generateEmpty3DVector();
    public ArrayList<Axis> sampled_axes = new ArrayList<>();
    public boolean interpolated = false;
    public boolean scan_symmetric = false;

    /** Constructors and copy**/
    public Microsensor(){
        this(0);
    }
    public Microsensor(Axis... axes){
        this(0, 0, new double[]{0.0, 0.0, 0.0}, axes);
    }
    public Microsensor(double radius){
        this(radius, 0, new double[]{0.0, 0.0, 0.0});
    }
    public Microsensor(double radius, double resolution){
        this(radius, resolution, new double[]{0.0, 0.0, 0.0});
    }
    public Microsensor(double radius, double resolution, double[] centre_point){
        this(radius, resolution, centre_point, new ArrayList<Axis>());
    }
    public Microsensor(double radius, double resolution, double[] centre_point, Axis... axes){
        this(radius, resolution, centre_point);
        addAxis(axes);
    }
    public Microsensor(double radius, double resolution, double[] centre_point, ArrayList<Axis> sampled_axes){
        super("microsensor");
        setRadius(radius);
        setResolution(resolution);
        setCentrePoint(centre_point);
        addAxis(sampled_axes);
    }
    public Microsensor getCopy(){
        Microsensor microsensor = new Microsensor(radius, resolution, centre_point.clone());
        microsensor.interpolated = interpolated;
        microsensor.scan_symmetric = scan_symmetric;
        microsensor.device_type = device_type;
        microsensor.device_id = device_id;
        for(Axis axis : sampled_axes)
            microsensor.addAxis(axis);
        return microsensor;
    }

    /** Initialise the substance sampler **/
    public void init(Model model){

        // set the radius to be equal to the shortest axis of the world
        if(radius == 0)
            setRadius(World.getInstance().getShortestMax(sampled_axes));

        // set the resolution to be equal to the grid cell size (on the x-axis)
        if(resolution == 0)
            setResolution(World.getInstance().getLargestGridCellSize(sampled_axes));
    }

    /** Run and get map **/
    public double[][] automate(String chemical_id){

        int axes = sampled_axes == null ? 1 : sampled_axes.size();
        int indices = (int)((scan_symmetric ? radius * 2 : radius)/resolution)+1;

        System.err.println("axes: " +axes);
        System.err.println("indeces: " +indices);
        double[][] results = new double[axes][indices];
        double[] position;

        // for each axis
        for(int j = 0; j < sampled_axes.size(); j++){

            // get the axis int representation (X=0, Y=1, Z=2)
            int axis = sampled_axes.get(j).ordinal();

            // reset the position to the center point
            position = centre_point.clone();

            // scan along the current axis, taking samples at regular intervals
            for(double i = 0; i <= (scan_symmetric ? radius * 2 : radius); i += resolution){

                // modify the position (scanning along the current axis)
                position[axis] = centre_point[axis] + i + (scan_symmetric ? -radius : 0);

                if(!World.getInstance().isInBounds(position))
                    continue;

                int index = (int)(i/resolution);
                if(index >= results[0].length)
                    continue;

                // take the sample and store it
                results[j % sampled_axes.size()][index] = sampleChemical(chemical_id, position);
            }
        }
        return results;
    }

    /** Get the concentration of a given substance at a given position **/
    public double sampleChemical(String chemical_id, double[] position){
        return interpolated ? World.getInstance().getExtracellularSheppardConcentration(chemical_id, position) : World.getInstance().getExtracellularConcentration(chemical_id, position);
    }

    /** Set/get the axes which are to be sampled (X,Y,Z) **/
    public void addAxis(Axis... axes){
        if(sampled_axes == null)
            sampled_axes = new ArrayList<>();
        for(Axis axis : axes)
            sampled_axes.add(axis);
    }
    public void addAxis(ArrayList<Axis> sampled_axes){
        this.sampled_axes = sampled_axes;
    }
    public void sampleAxes(Axis... axes){
        for(Axis axis : axes) sampled_axes.add(axis);
    }
    public ArrayList<Axis> getSampledAxes(){
        return sampled_axes;
    }

    /** Getters and setters **/
    public void setRadius(double radius){
        this.radius = radius;
    }
    public double getRadius(){
        return radius;
    }
    public void setResolution(double resolution){
        this.resolution = resolution;
    }
    public double getResolution(){
        return resolution;
    }
    public double[] getCentrePoint(){
        return centre_point;
    }
    public void setCentrePoint(double[] centre_point){
        this.centre_point = centre_point;
    }
    public void setScanSymmetric(boolean scan_symmetric){
        this.scan_symmetric = scan_symmetric;
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject json_data){
        super.parseJSONParameters(json_data);

        radius = json_data.has("radius") ? json_data.getDouble("radius") : World.getInstance().getShortestMax();
        resolution = json_data.has("resolution") ? json_data.getDouble("resolution") : World.getInstance().getGridCellSize();
        centre_point = new double[]{0.0, 0.0, 0.0};

        if(json_data.has("center_point")){
            JSONObject center_point_data = json_data.getJSONObject("center_point");
            for(Axis axis : Axis.values())
                centre_point[axis.ordinal()] = center_point_data.has(axis.toString().toLowerCase()) ? center_point_data.getDouble(axis.toString().toLowerCase()) : 0;
        }

        if(json_data.has("sampled_axes")){
            JSONObject sampled_axes_data = json_data.getJSONObject("sampled_axes");
            for(Axis axis : Axis.values())
                if(sampled_axes_data.has(axis.toString().toLowerCase()))
                    if(sampled_axes_data.getBoolean(axis.toString().toLowerCase()))
                        sampled_axes.add(axis);
        }
    }

    public void setInterpolated(boolean interpolated) {
        this.interpolated = interpolated;
    }
}
