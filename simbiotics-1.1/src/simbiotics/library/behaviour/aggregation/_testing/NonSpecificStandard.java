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

package simbiotics.library.behaviour.aggregation._testing;

import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import cx3dp.utilities.Matrix;
import simbiotics.utils.json.JSONObject;

/**
 * Created by jonny on 23/09/15.
 */
public class NonSpecificStandard extends Behaviour {

    // probably of an adhesion event
    private double force_constant;
    private double p_adhesion;
    private double range;
    private double range_factor;
    private double threshold_factor;

    /** NonSpecific Constructor(s) and copy **/
    public NonSpecificStandard(){}
    public NonSpecificStandard(double p_adhesion){
        this(p_adhesion, 20);
    }
    public NonSpecificStandard(double p_adhesion, double range_factor){
        this(p_adhesion, range_factor, 1.5);
    }
    public NonSpecificStandard(double p_adhesion, double range_factor, double threshold_factor){
        this(Constants.get("NON_SPECIFIC_CONSTANT"), p_adhesion, range_factor, threshold_factor);
    }
    public NonSpecificStandard(double force_constant, double p_adhesion, double range_factor, double threshold_factor){
        this.force_constant = force_constant;
        this.p_adhesion = p_adhesion;
        this.range_factor = range_factor;
        this.threshold_factor = threshold_factor;
        this.behaviour_type = "non_specific";
    }
    public iBehaviour getCopy() {
        return new NonSpecificStandard(p_adhesion, range_factor, threshold_factor);
    }

    public void apply(){}

    /** Run the module at each iteration **/
    public void run(){
        Geometry geometry = agent.getBody().getParentGeometry();

        range = range_factor * geometry.getRadius();

        for(PhysicalNode other : agent.getBody().getNeighboringPhysicalNodes()){

            // 'roll dice' on adhesion event occurring
            if(Math.random() > p_adhesion) continue;

            Geometry other_geometry = (Geometry) other;
            if(geometry.getId() > other_geometry.getId()) continue;

            double a1 = geometry.getAdherence();
            double a2 = other_geometry.getAdherence();

            double[] line = World.getInstance().getShortestVectorBetween(geometry, other_geometry);
            double distance = Matrix.norm(line);
            double r1 = geometry.getRadius();
            double r2 = other_geometry.getRadius();
            double threshold = threshold_factor * (r1+r2);
            double delta = range - distance;
            if(distance <= threshold) continue;

            double spring_constant = (a1 * a2) * force_constant;

            double[] dir = Matrix.normalize(line);
            double squeeze = (delta) * spring_constant;
            double[] force2on1 = Matrix.scalarMult(squeeze, dir);
            double normOfTheForce = Matrix.norm(force2on1);

            if(normOfTheForce < Math.min(r1, r2) * Constants.get("TIME_STEP"))
                force2on1 = Matrix.scalarMult(Math.min(r1, r2) * Constants.get("TIME_STEP"), Matrix.normalize(force2on1));

            geometry.applyForce(force2on1);
            other_geometry.applyForce(Maths.negativeMatrix(force2on1));
        }
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject module_data){
        force_constant = module_data.has("force_constant") ? module_data.getDouble("force_constant") : Constants.get("NON_SPECIFIC_CONSTANT");
        p_adhesion = module_data.has("p_adhesion") ? module_data.getDouble("p_adhesion") : 1;
        range_factor = module_data.has("range_factor") ? module_data.getDouble("range_factor") : Constants.get("DEFAULT_RANGE_FACTOR");
        threshold_factor = module_data.has("threshold_factor") ? module_data.getDouble("threshold_factor") : Constants.get("DEFAULT_THRESHOLD_FACTOR");
    }

    public void setPAdhesion(double p_adhesion){
        this.p_adhesion = p_adhesion;
    }

    public double getPAdhesion(){
        return p_adhesion;
    }

}
