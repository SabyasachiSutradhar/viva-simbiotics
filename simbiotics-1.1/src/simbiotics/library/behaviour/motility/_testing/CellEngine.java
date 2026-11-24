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

package simbiotics.library.behaviour.motility._testing;

import cx3dp.utilities.Matrix;
import simbiotics.utils.json.JSONObject;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;

import java.util.ArrayList;

import static cx3dp.utilities.Matrix.randomNoise;
import static cx3dp.utilities.Matrix.scalarMult;

/**
 * Created by jonny on 20/10/15.
 */
public class CellEngine extends Behaviour {

    public boolean distributed = false;
    public boolean reversing = true;
    public double engine_force = 0.5;
    public int direction = 1;
    public double p_change_direction = 0.001;

    private double sqrt_of_timestep;

    /** Random Walk Constructor(s) **/
    public CellEngine(){
        this(1);
    }
    public CellEngine(double engine_force){
        this.engine_force = engine_force;
        this.behaviour_type = "cell_engine";
        this.sqrt_of_timestep = Math.sqrt(Constants.get("TIME_STEP"));
    }
    public iBehaviour getCopy() {
        CellEngine cell_engine = new CellEngine();
        cell_engine.distributed = distributed;
        cell_engine.reversing = reversing;
        cell_engine.p_change_direction = p_change_direction;
        cell_engine.engine_force = engine_force;
        return cell_engine;
    }

    public void apply(){

    }

    /** Run the module at each iteration **/
    @Override
    public void run(){
        double[] tangent = null;

        if(reversing)
            if(Math.random() < p_change_direction * Constants.get("TIME_STEP"))
                direction *= -1;

        ArrayList<Geometry> full_body = getAgent().getFullBody();
        if(distributed){
            for(int i = 0; i < full_body.size(); i++){

                double[] l1 = null;
                double[] l2 = null;

                if(i == 0){
                    l1 = World.getInstance().getShortestVectorBetween(full_body.get(i).getMassLocation(), full_body.get(i + 1).getMassLocation());
                    tangent = Matrix.normalize(scalarMult(direction, Matrix.add(l1)));
                }

                else{
                    l1 = World.getInstance().getShortestVectorBetween(full_body.get(i - 1).getMassLocation(), full_body.get(i).getMassLocation());
                    if(i + 1 < full_body.size())
                        l2 = World.getInstance().getShortestVectorBetween(full_body.get(i).getMassLocation(), full_body.get(i + 1).getMassLocation());
                    else
                        l2 = l1;

                    tangent = Matrix.normalize(scalarMult(direction, Matrix.add(l1, l2)));
                }

                Geometry geometry = full_body.get(i);
                geometry.applyForce(scalarMult(direction * engine_force / full_body.size(), tangent));
            }
        }else{
            int i;
            int j;
            double[] l1;
            if(direction == 1){
                i = full_body.size() - 1;
                j = full_body.size() - 2;
                if(i < 0 || j < 0)
                    return;
            }else{
                i = 0;
                j = 1;
                if(i > full_body.size() || j > full_body.size())
                    return;
            }
            Geometry geometry = full_body.get(i);

            l1 = World.getInstance().getShortestVectorBetween(full_body.get(j).getMassLocation(), full_body.get(i).getMassLocation());
            tangent = Matrix.normalize(scalarMult(direction, l1));

            geometry.applyForce(scalarMult(direction * engine_force, tangent));
        }
    }

    public double[] generateRandomForce(double random_constant){
       return randomNoise(random_constant / sqrt_of_timestep, 3);
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject module_data){
    }
}
