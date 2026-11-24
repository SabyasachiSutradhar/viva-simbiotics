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

package simbiotics.library.morphologies;

import simbiotics.library.agents.Cell;
import simbiotics.plugs.base.Morphology;
import simbiotics.library.geometry.Sphere;
import simbiotics.core.engine.Constants;

/**
 * Created by jonny on 25/02/17.
 */
public class CoccusMorphology extends Morphology {

    public double radius = 0.5;

    public CoccusMorphology(){
        super("coccus");
        body_type = "singular";
    }
    public CoccusMorphology(double radius){
        super("coccus");
        this.radius = radius;
        body_type = "singular";
    }
    public CoccusMorphology getCopy(){
        CoccusMorphology sphere = new CoccusMorphology();
        sphere.radius = radius;
        sphere.morphology_id = morphology_id;
        return sphere;
    }
    public void install(Cell cell, double[] position){
        Sphere sphere = new Sphere(radius*2);
        sphere.setBirthDiameter(radius * 2);
        sphere.setDiameter(radius * 2);

        // install this geometry as the parent
        SphericalBody body = new SphericalBody(body_type);
        body.addParentGeometry(sphere, position);
        cell.installBody(body);

        double diameter_variation = sphere.getBirthDiameter() * Constants.get("INITIAL_VOLUME_VARIATION");
        double diameter = (radius *2)- (diameter_variation / 2) + (Math.random() * diameter_variation);
        sphere.setDensityByTargetDiameter(diameter);
    }

}
