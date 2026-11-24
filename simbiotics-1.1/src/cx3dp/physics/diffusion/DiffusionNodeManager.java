/*
Copyright (C) 2009 Frédéric Zubler, Rodney J. Douglas,
Dennis Göhlsdorf, Toby Weston, Andreas Hauri, Roman Bauer,
Sabina Pfister & Adrian M. Whatley.

This file is part of CX3D.

CX3D is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

CX3D is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with CX3D.  If not, see <http://www.gnu.org/licenses/>.
*/

package cx3dp.physics.diffusion;

import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.visualisation.graphics.drawers.NotRecivedDiffNode;
import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.spacialOrganisation.commands.CommandCollector;
import cx3dp.utilities.HashT;
import cx3dp.utilities.serialisation.CustomSerializable;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

public class DiffusionNodeManager implements Serializable, CustomSerializable {

    // substance list
    private ArrayList<String> chemicals = new ArrayList<String>();

    // children diffusion nodes
    private HashT<Long, AbstractDiffusionNode> nodes = new HashT<Long, AbstractDiffusionNode>();

    // diffusion margins between remote partitions
    private HashT<String, DiffusionMargin> margins = new HashT<String, DiffusionMargin>();

    private HashT<String, HashT<Long, AbstractDiffusionNode>> prefetched = new HashT<String, HashT<Long, AbstractDiffusionNode>>();

    /** Singleton pattern **/
    private static DiffusionNodeManager m = new DiffusionNodeManager();
    public static DiffusionNodeManager getInstance(){
        return m;
    }

    /** Add a diffusion node to this manager **/
    public void addDiffusionNode(AbstractDiffusionNode node){
        node.address.setHost(Hosts.getLocalHost());
        nodes.put(node.address.id, node);
        applyAddressChanges(node.address);
    }

    /** Remove a diffusion node from this manager **/
    public void removeDiffusionNode(AbstractDiffusionNode node){
        if(!nodes.containsKey(node.address.id))
            throw new RuntimeException("could not remove this why?");
        nodes.remove(node.address.id);
        //debug_checkForDoubles();
    }


    /**
     * Returns true if the given diffusion address exists locally
     *
     * @param address   The diffusion address to check
     * @return          True if the diffusion address exists locally, false if it's remote
     */
    public boolean containsLocally(DiffusionAddress address){
        return nodes.containsKey(address.id);
    }

    /**
     * Returns true if the given diffusion address exists locally or in a margin of a remote partition
     *
     * @param address   The diffusion address to check
     * @return          True if the diffusion address exists locally or in a margin
     */
    public boolean contains(DiffusionAddress address){
        if(containsLocally(address)) return true;
        if(!prefetched.containsKey(address.getHost()))
            throw new RuntimeException("DiffusionNodeManager.contains : Diffusion address does not exist!");
        if(prefetched.get(address.getHost()).containsKey(address.id))
            return true;
        return false;
    }



    ///////////////////////////////////////////////////////////////////////////
    ////////            Apply                                       ///////////
    ///////////////////////////////////////////////////////////////////////////

    public void applyAddressChanges(ArrayList<DiffusionAddress> adds){
        for(DiffusionAddress diffusionAddress : adds) DiffReg.getInstance().put(diffusionAddress);
    }


    public void applyAddressChanges(DiffusionAddress diffusionAddress){
        DiffReg.getInstance().put(diffusionAddress);
    }


    ///////////////////////////////////////////////////////////////////////////
    ////////            Neighbours                                  ///////////
    ///////////////////////////////////////////////////////////////////////////

    public void checkNeighbours(){
        try{
            nodes.startIteration();
            for(AbstractDiffusionNode o : nodes.values()){
                o.checkNeighbours();
            }
        }finally{
            nodes.stopIteration();
        }
    }



    ///////////////////////////////////////////////////////////////////////////
    ////////            Diffusion nodes                             ///////////
    ///////////////////////////////////////////////////////////////////////////

    /**
     * Gets all leaf nodes in the diffusion node tree
     *
     * @return     List of diffusion leaf nodes
     */
    public ArrayList<AbstractDiffusionNode> getAllDiffusionLeaves(){
        ArrayList<AbstractDiffusionNode> leaf_nodes = new ArrayList<>();
        for(AbstractDiffusionNode diffusion_node : nodes.values())
            if(diffusion_node.isLeaf())
                leaf_nodes.add(diffusion_node);
        return leaf_nodes;
    }

    /**
     * Get a diffusion node by its address
     *
     * @param address   The address of the diffusion node
     * @return          The corresponding diffusion node
     */
    public AbstractDiffusionNode getDiffusionNode(DiffusionAddress address){
        AbstractDiffusionNode n = null;
        if(nodes.containsKey(address.id))
            n = nodes.get(address.id);

        else if(!address.isLocal()){
            if(!prefetched.containsKey(address.getHost()))
                throw new RuntimeException("remotehostInexistent");

            if(!prefetched.get(address.getHost()).containsKey(address.id)){
                NotRecivedDiffNode.add(address);
                printRecursiveUP(address);
                throw new RuntimeException("this is not local nor margined!");
            }

            n = prefetched.get(address.getHost()).get(address.id);
        }

        if(n == null){
            NotRecivedDiffNode.add(address);
            throw new RuntimeException("not containging key" + address.id);
        }

        return n;
    }

    /**
     * Get a list of diffusion nodes from a given list of diffusion node address
     *
     * @param addresses     The list of diffusion node addresses
     * @return              The list of corresponding diffusion nodes
     */
    public ArrayList<AbstractDiffusionNode> getDiffusionNodes(ArrayList<Long> addresses){
        ArrayList<AbstractDiffusionNode> diffusion_nodes = new ArrayList<AbstractDiffusionNode>();
        for(Long diffusion_address : addresses)
            diffusion_nodes.add(getDiffusionNode(DiffReg.getInstance().get(diffusion_address)));
        return diffusion_nodes;
    }

    public ArrayList<AbstractDiffusionNode> getLocalDiffusionNodes(ArrayList<Long> addresses){
        ArrayList<AbstractDiffusionNode> res = new ArrayList<AbstractDiffusionNode>();
        for(Long o : addresses){
            DiffusionAddress s = DiffReg.getInstance().get(o);
            if(s.isLocal())
                res.add(nodes.get(s.id));
        }
        return res;
    }

    public int getDiffusionNodeCount(){
        return nodes.size();
    }

    public ArrayList<AbstractDiffusionNode> getLocalDiffusionNodes(){
        return new ArrayList<>(nodes.values());
    }


    public ArrayList<AbstractDiffusionNode> getNodesAtInterface(EnvironmentInterface environment_interface){
        ArrayList<AbstractDiffusionNode> leaves = getAllDiffusionLeaves();
        ArrayList<AbstractDiffusionNode> nodes = new ArrayList<>();

        for(AbstractDiffusionNode node : leaves)
            if(node.touches(environment_interface))
                nodes.add(node);

        return nodes;
    }

    ///////////////////////////////////////////////////////////////////////////
    ////////            Margins                                     ///////////
    ///////////////////////////////////////////////////////////////////////////

    /**
     * Generate the diffusion margins for a given host and a given set of diffusion nodes
     * @param host                      The host name
     * @param nodes_to_generate_for     The list of nodes to generate the margins for
     * @return                          The map of margins (diffusion address -> diffusion margin)
     */
    public HashT<String, DiffusionMargin> generateDiffusionMargins(String host, ArrayList<AbstractDiffusionNode> nodes_to_generate_for){
        HashT<String, DiffusionMargin> margins = new HashT<>();
        for(AbstractDiffusionNode diffusion_node : nodes_to_generate_for){
            if(!diffusion_node.isLeaf())
                continue;
            for(DiffusionAddress diffusion_address : diffusion_node.getNeighbourAddresses()){
                if(diffusion_address.getHost().equals(host))
                    continue;

                if(!margins.containsKey(diffusion_address.getHost())){
                    margins.put(diffusion_address.getHost(), new DiffusionMargin());
                    margins.get(diffusion_address.getHost()).host = diffusion_address.getHost();
                    margins.get(diffusion_address.getHost()).tobesent = new HashT<Long, AbstractDiffusionNode>();
                }
                DiffusionMargin margin = margins.get(diffusion_address.getHost());
                margin.tobesent.put(diffusion_address.id, DiffusionNodeManager.getInstance().getDiffusionNode(diffusion_address));
            }
        }
        return margins;
    }

    public void generateDiffusionMargin(){
        margins = new HashT<String, DiffusionMargin>();
        DiffusionMargin dprev = null;
        DiffusionMargin dnext = null;

        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        nodes.startIteration();

        for(AbstractDiffusionNode o : nodes.values()){
            if(!o.isLeaf()) continue;
            double curupper = Math.min(o.address.getUpperLeftCornerFront()[0], o.address.getLowerRightCornerBack()[0]);
            if(curupper < min){
                min = curupper;
                dnext = new DiffusionMargin();
                margins.put(Hosts.getNextHost(), dnext);

            }
            double curlower = Math.max(o.address.getUpperLeftCornerFront()[0], o.address.getLowerRightCornerBack()[0]);
            if(curlower > max){
                max = curlower;
                dprev = new DiffusionMargin();
                margins.put(Hosts.getPrevHost(), dprev);
            }
        }
        for(AbstractDiffusionNode o : nodes.values()){
            if(!o.isLeaf()) continue;
            if(Hosts.getNextActive()){
                double curupper = Math.min(o.address.getUpperLeftCornerFront()[0], o.address.getLowerRightCornerBack()[0]);

                if(Math.abs(curupper - min) < 30){
                    dnext.tobesent.put(o.getAddress().id, o);
                }
            }
            if(Hosts.getPrevActive()){
                double curlower = Math.max(o.address.getUpperLeftCornerFront()[0], o.address.getLowerRightCornerBack()[0]);
                if(Math.abs(curlower - max) < 30){
                    dprev.tobesent.put(o.getAddress().id, o);
                }
            }
        }
        nodes.stopIteration();
    }


    public DiffusionMargin getDiffusionMargin(String host){
        if(!margins.containsKey(host)){
            DiffusionMargin d = new DiffusionMargin();
            d.tobesent = new HashT<Long, AbstractDiffusionNode>();
            return d;
        }
        return margins.get(host);
    }

    public HashT<String, DiffusionMargin> getDiffusionMargins(){
        return margins;
    }

    public void sendDiffusionMargin(){
        for(String host : margins.keySet()){
            DiffusionMargin m = margins.get(host);
            CommandCollector.get(host).diffMargin = m;
            m.prepareSend();
        }
    }



    ///////////////////////////////////////////////////////////////////////////
    ////////            Prefetching                                 ///////////
    ///////////////////////////////////////////////////////////////////////////

    public void setPrefetched(String s, HashT<Long, AbstractDiffusionNode> o){
        //		if(prefetched.containsKey(s))
        //		{
        //			for (Long l : prefetched.get(s).keySet()) {
        //				DiffReg.getInstance().remove(l);
        //			}
        //		}
        prefetched.put(s, o);
        //		debug_checkForDoubles();
        //		debug_checkForLocalNeighbourConsistenn();
    }

    public void clearPrefetched(String s){
        prefetched.remove(s);
        //debug_checkForDoubles();
    }

    public ArrayList<AbstractDiffusionNode> getRemoteDiffusionNodes(){
        ArrayList<AbstractDiffusionNode> o = new ArrayList<AbstractDiffusionNode>();
        for(String s : prefetched.keySet()){
            o.addAll(prefetched.get(s).values());
        }

        return o;
    }


    public ArrayList<AbstractDiffusionNode> getAllLocalDiffusionNodes(){
        return new ArrayList<AbstractDiffusionNode>(nodes.values());
    }

    public boolean adjustSizeToNeighbours(){

        nodes.startIteration();
        for(AbstractDiffusionNode n1 : nodes.values()){
            for(DiffusionAddress n2 : n1.getNeighboursAddresses()){
                if(n1.getVolume() / 8 > n2.getVolume()){
                    nodes.stopIteration();
                    n1.introduceLayer();

                    return true;
                }
            }
        }
        nodes.stopIteration();
        return false;
    }

    public HashT<Long, AbstractDiffusionNode> getAllLeavesOfHost(String host){
        HashT<Long, AbstractDiffusionNode> remotenodes = new HashT<Long, AbstractDiffusionNode>();
        if(Hosts.getLocalHost().equals(host)){
            try{
                nodes.startIteration();
                for(AbstractDiffusionNode n : this.nodes.values()){
                    if(n.isLeaf()){
                        remotenodes.put(n.address.id, n);
                    }
                }
            }finally{
                nodes.stopIteration();
            }
        }else{
            for(AbstractDiffusionNode n : this.prefetched.get(host).values()){

                remotenodes.put(n.address.id, n);
            }
        }
        return remotenodes;
    }

    public void updatePrefetched(String host, HashT<Long, AbstractDiffusionNode> tobesent){

        if(!prefetched.containsKey(host)){
            prefetched.put(host, new HashT<Long, AbstractDiffusionNode>());
        }
        HashT<Long, AbstractDiffusionNode> temp = prefetched.get(host);
        for(long l : tobesent.keySet()){
            temp.put(l, tobesent.get(l));
        }
    }

    public void setToBeDiffused(Set<String> key_set){
        chemicals = new ArrayList<>(key_set);

    }

    public ArrayList<String> getChemicals(){
        return chemicals;
    }




    private void printRecursiveUP(DiffusionAddress address){
        String s = Long.toString(address.id, 8);
        for(int i = 0; i < s.length(); i++){
            s = s.substring(0, s.length() - 1);
            long l = Long.parseLong(s, 8);
            OutD.println("contains:" + s + " : " + this.prefetched.get(address.getHost()).containsKey(l));
        }
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Debugging                   ////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void debug_checkForDoubles(){
        for(Long s : nodes.keySet()){
            for(AbstractDiffusionNode o : getRemoteDiffusionNodes())
                if(o.getAddress().equals(DiffReg.getInstance().get(s)))
                    throw new RuntimeException("got same 2x");

        }
    }

    public void debug_checkForLocalNeighbourConsistensy(){
        for(AbstractDiffusionNode s : nodes.values()){
            for(DiffusionAddress o : s.getNeighboursAddresses()){
                if(o == null)
                    continue;
                if(o.isLocal() && !o.containedLocal())
                    throw new RuntimeException("inconsistent!");
                if(!o.isLocal() && o.containedLocal())
                    throw new RuntimeException("inconsistent!2");

            }
        }
    }

    public void debug_checkForRemoteNeighbourConsistensy(){
        for(AbstractDiffusionNode s : nodes.values()){
            for(DiffusionAddress o : s.getNeighboursAddresses()){
                if(!o.isLocal()){
                    boolean contained = false;
                    for(String k : prefetched.keySet())
                        contained |= prefetched.get(k).containsKey(o.id);

                    if(!contained){
                        NotRecivedDiffNode.add(o);
                        throw new RuntimeException("not contained at all!");
                    }
                    for(String k : prefetched.keySet()){
                        if(prefetched.get(k).containsKey(o.id) && !o.getHost().equals(k))
                            throw new RuntimeException("remotley inconsistent!");
                        if(!prefetched.get(k).containsKey(o.id) && o.getHost().equals(k))
                            throw new RuntimeException("remotley inconsistent!");
                    }
                }
            }
        }
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{
        int num_of_substances = is.readInt();
        for(int i = 0; i < num_of_substances; i++)
            chemicals.add(is.readUTF());

        int num_of_nodes = is.readInt();
        for(int i = 0; i < num_of_nodes; i++){
            long node_address_id = is.readLong();
            AbstractDiffusionNode node = new DiffusionNode(false);
            node.deserialize(is);
            node.getAddress().setHost(Hosts.getLocalHost());
            node.installLocally();
            DiffReg.getInstance().put(node.getAddress());
            nodes.put(node_address_id, node);
        }
    }

    public void serialize(DataOutputStream os) throws IOException {
        os.writeInt(chemicals.size());
        for(String substance_id : chemicals)
            os.writeUTF(substance_id);

        os.writeInt(nodes.size());
        for(Map.Entry<Long, AbstractDiffusionNode> node : nodes.entrySet()){
            os.writeLong(node.getKey());
            node.getValue().serialize(os);
        }


    }

}

