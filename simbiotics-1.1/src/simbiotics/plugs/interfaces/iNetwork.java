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

package simbiotics.plugs.interfaces;

import simbiotics.utils.logic.operators.BooleanOperator;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 19/01/16.
 */
public interface iNetwork<tNode> {

    /** Run the network **/
    void run();

    /** Add a node to the network **/
    void addNode(tNode node);

    /** Get a specific node **/
    tNode getNode(String node_id);

    /** Add a relation between two nodes in the network **/
    void addEdge(String node_a, String edge, String node_b);

    /** Add a relation between two nodes in the network **/
    void addEdge(String node_a, String edge, String node_b, BooleanOperator operator);

    /** Set the list of nodes in the network **/
    void setNodes(ArrayList<tNode> nodes);

    /** Get a list of the nodes in the network **/
    ArrayList<tNode> getNodes();

    /** Get a copy of the network **/
    iNetwork getCopy();

    /** Merge this network with another **/
    void merge(iNetwork<tNode> other_network);

    /** Get the network type **/
    String getNetworkType();

    /** Serialization/deserialization (saving and loading) **/
    void deserialize(DataInputStream is) throws IOException;
    void serialize(DataOutputStream os) throws IOException;
}
