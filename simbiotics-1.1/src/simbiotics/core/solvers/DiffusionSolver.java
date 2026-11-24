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

package simbiotics.core.solvers;

import cx3dp.physics.diffusion.AbstractDiffusionNode;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;

/**
 * Created by jonny on 09/07/15
 *
 */
public abstract class DiffusionSolver implements Serializable {
    protected AbstractDiffusionNode node;
    protected int node_depth;
    protected String id;

    /** Constructors **/
    public DiffusionSolver(String id){
        this(id, 0);
    }
    public DiffusionSolver(String id, int node_depth){
        this.id = id;
        this.node_depth = node_depth;
    }
    public DiffusionSolver(String id, AbstractDiffusionNode node){
        this.id = id;
        this.node = node;
    }

    /** Abstract methods **/
    public abstract void solve(AbstractDiffusionNode node);
    public abstract DiffusionSolver installInto(AbstractDiffusionNode node);

    /** Getters and Setters **/
    public void setDiffusionNode(AbstractDiffusionNode node){
        this.node = node;
    }
    public AbstractDiffusionNode getDiffusionNode(){
        return node;
    }
    public int getNodeDepth() {
        return node_depth;
    }
    public void setNodeDepth(int depth) {
        this.node_depth = depth;
    }

    public String getID(){
        return id;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////
    public void deserialize(DataInputStream is) throws IOException {
        node_depth = is.readInt();
    }
    public void serialize(DataOutputStream os) throws IOException {
        os.writeInt(node_depth);
    }


}
