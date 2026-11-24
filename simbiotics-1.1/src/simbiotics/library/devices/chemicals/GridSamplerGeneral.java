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
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.Device;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.VoxelDrawer;
import simbiotics.library.devices.chemicals.grid_samples.iGridSampleOld;
import simbiotics.utils.json.JSONObject;
import simbiotics.utils.tools.model_encoding.Encoding;

import java.util.ArrayList;

/**
 * Created by jonny on 12/07/15.
 */
public class GridSamplerGeneral<T> extends Device {
    private double radius;
    private double resolution;
    private double[] centre_point;
    private ArrayList<Axis> sampled_axes;
    private VoxelDrawer voxel_drawer;
    private iGridSampleOld sample_protocol;

    public void setVoxelDrawer(VoxelDrawer voxel_drawer){
        this.voxel_drawer = voxel_drawer;
    }

    /** Constructors and copy**/
    public GridSamplerGeneral(){
        this(0);
    }
    public GridSamplerGeneral(Axis... axes){
        this(0, 0, new double[]{0.0, 0.0, 0.0}, axes);
    }
    public GridSamplerGeneral(double radius){
        this(radius, 0, new double[]{0.0, 0.0, 0.0});
    }
    public GridSamplerGeneral(double radius, double resolution){
        this(radius, resolution, new double[]{0.0, 0.0, 0.0});
    }
    public GridSamplerGeneral(double radius, double resolution, double[] centre_point){
        this(radius, resolution, centre_point, new ArrayList<Axis>());
    }
    public GridSamplerGeneral(double radius, double resolution, double[] centre_point, Axis... axes){
        this(radius, resolution, centre_point);
        setSampledAxes(axes);
    }
    public GridSamplerGeneral(double radius, double resolution, double[] centre_point, ArrayList<Axis> sampled_axes){
        super("substance_sampler");
        setRadius(radius);
        setResolution(resolution);
        setCentrePoint(centre_point);
        setSampledAxes(sampled_axes);
    }
    public GridSamplerGeneral getCopy(){
        return new GridSamplerGeneral(radius, resolution, centre_point.clone(), new ArrayList<>(sampled_axes));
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
    public T[][] automate(String chemical_id){
        T[][] results = (T[][])new Object[sampled_axes.size()][(int)(radius/resolution)+1];
        double[] position;

        // for each axis
        for(int j = 0; j < sampled_axes.size(); j++){

            // get the axis int representation (X=0, Y=1, Z=2)
            int axis = sampled_axes.get(j).ordinal();

            // reset the position to the center point
            position = centre_point.clone();

            // scan along the current axis, taking samples at regular intervals
            for(double i = 0; i <= radius; i += resolution){

                // modify the position (scanning along the current axis)
                position[axis] = centre_point[axis] + i;

                int index = (int)(i/resolution);
                if(index >= results[0].length)
                    continue;

                // take the sample and store it
                Encoding encoding = new Encoding();
                encoding.addData("chemical_id", chemical_id);
                encoding.addData("position", position);

                T measurement = sampleGrid(encoding);

                results[j % sampled_axes.size()][index] = measurement;
            }
        }
        return results;
    }

    /** Get the concentration of a given substance at a given position **/
    public T sampleGrid(Encoding criteria){
        return (T)sample_protocol.takeSample(criteria);
    }

    /** Set/get the axes which are to be sampled (X,Y,Z) **/
    public void setSampledAxes(Axis... axes){
        if(sampled_axes == null)
            sampled_axes = new ArrayList<>();
        for(Axis axis : axes)
            sampled_axes.add(axis);
    }
    public void setSampledAxes(ArrayList<Axis> sampled_axes){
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
}
