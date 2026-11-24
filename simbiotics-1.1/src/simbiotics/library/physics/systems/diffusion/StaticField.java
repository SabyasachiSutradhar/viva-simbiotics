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

package simbiotics.library.physics.systems.diffusion;

import simbiotics.core.solvers.DiffusionSolver;
import simbiotics.utils.maths.Maths;
import cx3dp.physics.diffusion.AbstractDiffusionNode;

/**
 * Created by jonny on 09/07/15.
 */
public class StaticField extends DiffusionSolver {


    /** Constructors **/
    public StaticField(){
        this(0);
    }
    public StaticField(int nodeDepth){
        super("static", nodeDepth);
    }
    public StaticField(double max_grid_width, double max_cell_width){
        super("static", 1 + Maths.log2((int) (max_grid_width / max_cell_width)));
    }
    public StaticField(AbstractDiffusionNode node){
        super("static", node);
    }

    /** Install a diffusion node into a new copy of this system **/
    @Override
    public DiffusionSolver installInto(AbstractDiffusionNode node) {
        return this;
    }

    /** Run the diffusion algorithm **/
    public void solve(AbstractDiffusionNode node) {

    }
}
