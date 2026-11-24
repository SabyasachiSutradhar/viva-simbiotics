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

package simbiotics.utils.logic.network;

import simbiotics.utils.logic.operators.BooleanOperator;
import simbiotics.utils.logic.propositional.Proposition;
import simbiotics.utils.logic.propositional.iProposition;
import simbiotics.plugs.interfaces.iNetwork;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 17/01/16.
 */
public class BooleanNetwork implements iNetwork<BooleanNetworkNode> {

    // network type
    private String network_type = "boolean_network";

    // nodes in the network
    public ArrayList<BooleanNetworkNode> nodes = new ArrayList<>();
    public ArrayList<BooleanRule> edges = new ArrayList<>();
   // private HashMap<String, Tuple<String, String, String>> node_edge_map = new HashMap<>();

    /** Constructors and copy **/
    public BooleanNetwork(){
        setNodes(new ArrayList<BooleanNetworkNode>());
    }
    public BooleanNetwork(ArrayList<BooleanNetworkNode> nodes){
        setNodes(nodes);
    }
    public BooleanNetwork getCopy(){
        BooleanNetwork new_network = new BooleanNetwork();

        // add all of the nodes to the network
        for(BooleanNetworkNode node : nodes)
            copyNodeIntoNetwork(node, new_network);

        // add all of the edges (build the transition propositional logic)
        for(BooleanNetworkNode node : nodes)
            copyEdgesIntoNetwork(node, new_network);

        // add all of the edges (build the transition propositional logic)
        for(BooleanRule edge_entry : edges)
            new_network.edges.add(edge_entry.getCopy());

        return new_network;
    }

    /** Run the network one time step**/
    public void run(){

        // calculate the mew state of the network
        for(BooleanNetworkNode node: nodes)
            node.evaluate();

        // update the network synchronously
        for(BooleanNetworkNode node: nodes)
            node.update();
    }

    /** Copy a node into a given network **/
    public void copyNodeIntoNetwork(BooleanNetworkNode node,  BooleanNetwork network){
        network.addNode(new BooleanNetworkNode(node.getId(), node.getState()));
    }

    /** Copy edges of a node into a given network **/
    public void copyEdgesIntoNetwork(BooleanNetworkNode node, BooleanNetwork network){

        // get the node to be copied, and extract its transition proposition (state change rules)
        Proposition old_transition = node.getTransition();
        if(old_transition == null) return;

        // for each sub proposition in the transition, add it to the new node
        for(iProposition proposition : old_transition.getPropositionTree())
            copyEdgeIntoNetwork((Proposition) proposition, node.getId(), network);
    }

    /** Copy a specific edge into a given node **/
    public void copyEdgeIntoNetwork(Proposition proposition, String target_node, BooleanNetwork network){

        // if this is only a partial leaf (has children on left branch but not right)
        if(proposition.getElementA().hasChildren()){

            // only add the right branch (as this will be attached to the left branch after it is built)
            BooleanNetworkNode element_b = (BooleanNetworkNode)proposition.getElementB();
            network.addEdge(element_b.getId(), generateEffector(proposition.getNegateB()), target_node, proposition.getOperator());
            return;
        }

        BooleanNetworkNode element_a = (BooleanNetworkNode)proposition.getElementA();

        if(!proposition.isComposite()){
            network.addEdge(element_a.getId(), generateEffector(proposition.getNegateA()), target_node);
            return;
        }

        BooleanNetworkNode element_b = (BooleanNetworkNode)proposition.getElementB();
        network.addEdge(element_a.getId(), generateEffector(proposition.getNegateA()), target_node, proposition.getOperator());
        network.addEdge(element_b.getId(), generateEffector(proposition.getNegateB()), target_node, proposition.getOperator());
    }

    /** Generate the effector (edge type) from a given boolean (true = ACTIVES, false = INHIBITS) **/
    public String generateEffector(boolean negative){
        if(negative){
            return "INHIBITS";
        }else{
            return "ACTIVATES";
        }
    }

    public void generateNodePropositions(){
        for(BooleanRule edge : edges){
            getNode(edge.state_b).addEdge(getNode(edge.state_a), edge.transition, BooleanOperator.valueOf(edge.operator));
        }
    }

    /** Getters and setters **/
    public void setNodes(ArrayList<BooleanNetworkNode> nodes){
        this.nodes = nodes;
    }
    public ArrayList<BooleanNetworkNode> getNodes(){
        return nodes;
    }

    /** Add a node to the network **/
    public void addNode(BooleanNetworkNode node){
        nodes.add(node);
    }

    /** Add a relation between two nodes in the network **/
    public void addEdge(String node_a, String edge, String node_b){
        getNode(node_b).addEdge(getNode(node_a), edge);
        edges.add(new BooleanRule(node_a, edge, node_b));
    }

    /** Add a relation between two nodes in the network **/
    public void addEdge(String node_a, String edge, String node_b, BooleanOperator operator){
        getNode(node_b).addEdge(getNode(node_a), edge, operator);
        edges.add(new BooleanRule(node_a, edge, node_b, operator.toString()));
    }

    /** Get a node in the network via its ID **/
    public BooleanNetworkNode getNode(String node_id){
        for(BooleanNetworkNode node : nodes)
            if(node.getId().equals(node_id))
                return node;
        return null;
    }

    /** Merge a given network into this betwork **/
    public void merge(iNetwork<BooleanNetworkNode> other_network){
        boolean node_exists;

        // (1) copy all new nodes to the network
        for(BooleanNetworkNode new_node: other_network.getNodes()){
            node_exists = false;
            for(BooleanNetworkNode existing_node : nodes){
                if(new_node.getId().equals(existing_node.getId())){
                    node_exists = true;
                    break;
                }
            }
            if(!node_exists)
                copyNodeIntoNetwork(new_node, this);
        }

        // (2) add all new edges to the network
        for(BooleanNetworkNode node : other_network.getNodes())
            copyEdgesIntoNetwork(node, this);

    }

    /** Print out the network **/
    public String toString(){
        String string = "";

        for(BooleanNetworkNode node : nodes)
            string.concat(node.toString() + "\n");

        return string;
    }

    public String getNetworkType(){
        return network_type;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        int num_of_nodes = is.readInt();
        nodes = new ArrayList<>(num_of_nodes);
        for(int i = 0; i < num_of_nodes; i++){
            String node_id = is.readUTF();
            boolean node_state = is.readBoolean();
            BooleanNetworkNode node = new BooleanNetworkNode(node_id, node_state);
            node.deserialize(is);
            addNode(node);
        }
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        os.writeInt(nodes.size());
        for(BooleanNetworkNode node : nodes){
            os.writeUTF(node.getId());
            os.writeBoolean(node.getState());
            node.serialize(os);
        }
    }

}
