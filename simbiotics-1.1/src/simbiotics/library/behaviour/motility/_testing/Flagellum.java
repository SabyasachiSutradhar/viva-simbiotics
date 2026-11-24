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

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.engine.Constants;
import cx3dp.utilities.Matrix;

/**
 * Created by jonny on 30/06/15.
 */
public class Flagellum extends Behaviour {

    /** Conjugation Constructor(s) **/
    public Flagellum(){

    }

    public void apply(){

    }

    /** Run the module at each iteration **/
    @Override
    public void run() {
        Geometry geometry = agent.getGeometry();
        geometry.applyForce(Matrix.scalarMult(Constants.get("FLAGELLAR_FORCE_CONSTANT"), geometry.getDirection()));
    }

    /** Get a copy of this module **/
    @Override
    public iBehaviour getCopy() {
        return new Flagellum();
    }
}
