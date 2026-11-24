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
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import simbiotics.utils.json.JSONObject;

import java.util.ArrayList;

/**
 * Created by jonny on 12/07/15.
 */
public class SubstanceSampler extends Device {
    private double radius;
    private double resolution;
    private double[] centre_point;
    private String substance_id;
    private ArrayList<Axis> sampled_axes;

    /** Constructors **/
    public SubstanceSampler(){
        this(Axis.X, Axis.Y, Axis.Z);
    }
    public SubstanceSampler(Axis... axes){
        this(0, 0, new double[]{0.0, 0.0, 0.0}, axes);
    }
    public SubstanceSampler(double radius){
        this(radius, 0, new double[]{0.0, 0.0, 0.0});
    }
    public SubstanceSampler(double radius, double resolution){
        this(radius, resolution, new double[]{0.0, 0.0, 0.0});
    }
    public SubstanceSampler(double radius, double resolution, double[] centre_point){
        this(radius, resolution, centre_point, new ArrayList<Axis>());
    }
    public SubstanceSampler(double radius, double resolution, double[] centre_point, Axis... axes){
        this(radius, resolution, centre_point);
        setSampledAxes(axes);
    }
    public SubstanceSampler(double radius, double resolution, double[] centre_point, ArrayList<Axis> sampled_axes){
        super("substance_sampler");
        setSubstanceId(substance_id);
        setRadius(radius);
        setResolution(resolution);
        setCentrePoint(centre_point);
        setSampledAxes(sampled_axes);
    }
    public SubstanceSampler getCopy(){
        return new SubstanceSampler(radius, resolution, centre_point.clone(), new ArrayList<>(sampled_axes));
    }

    public void parseJSONParameters(JSONObject json_data){
        super.parseJSONParameters(json_data);

        radius = json_data.has("radius") ? json_data.getDouble("radius") : 0;
        resolution = json_data.has("resolution") ? json_data.getDouble("resolution") : 0;
        substance_id = json_data.has("chemical_id") ? json_data.getString("chemical_id") : "";

        centre_point = new double[]{0.0, 0.0, 0.0};
        if(json_data.has("center_point")){
            centre_point[0] = json_data.has("x") ? json_data.getDouble("x") : 0;
            centre_point[1] = json_data.has("y") ? json_data.getDouble("y") : 0;
            centre_point[2] = json_data.has("z") ? json_data.getDouble("z") : 0;
        }

        if(json_data.has("sampled_axes")){
            centre_point[0] = json_data.has("x") ? json_data.getDouble("x") : 0;
            centre_point[1] = json_data.has("y") ? json_data.getDouble("y") : 0;
            centre_point[2] = json_data.has("z") ? json_data.getDouble("z") : 0;
        }
    }

    /** Initialise the substance sampler **/
    public void init(Model model){

        // set the radius to be equal to the shortest axis of the world
        if(radius == 0)
            setRadius(World.getInstance().getShortestMax());

        // set the resolution to be equal to the grid cell size (on the x-axis)
        if(resolution == 0)
            setResolution(World.getInstance().getGridCellSize());
    }

    /** Run and get map **/
    public double[][] automate(String substance_id){
        double[][] results = new double[sampled_axes.size()][(int)(radius/resolution)];
        double[] position;

        // for each axis
        for(int j = 0; j < sampled_axes.size(); j++){

            // get the axis int representation (X=0, Y=1, Z=2)
            int axis = sampled_axes.get(j).ordinal();

            // reset the position to the center point
            position = centre_point.clone();

            // scan along the current axis, taking samples at regular intervals
            for(double i = 0; i < radius; i += resolution){

                // modify the position (scanning along the current axis)
                position[axis] = centre_point[axis] + i;

                int index = (int)(i/resolution);
                if(index >= results[0].length) continue;

                // take the sample and store it
                results[j % sampled_axes.size()][index] = sampleSubstance(substance_id, position);
            }
        }
        return results;
    }

    /** Get the concentration of a given substance at a given position **/
    public double sampleSubstance(String substance_id, double[] position){
        return PartitionManagerResolver.I().getByCoordinate(position).getDiffusionNode().getConcentration(substance_id, position);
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
    public String getSubstanceId(){
        return substance_id;
    }
    public void setSubstanceId(String substance_id){
        this.substance_id = substance_id;
    }

}
