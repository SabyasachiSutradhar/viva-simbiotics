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


import cx3dp.spacialOrganisation.AbstractPartitionManager;
import cx3dp.spacialOrganisation.PartitionManagerResolver;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.core.solvers.DiffusionSolver;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import cx3dp.utilities.serialisation.CustomSerializable;
import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.physics.Volumen;
import cx3dp.utilities.HashT;
import cx3dp.utilities.Matrix;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;


public abstract class AbstractDiffusionNode implements Serializable, Volumen, CustomSerializable {


    /**
     *
     */
    private static final long serialVersionUID = -5542519493299094034L;

    public double resistance = 0;
    public ArrayList<Long> sub_nodes = new ArrayList<Long>(8);
    public ArrayList<Long> neighbour_addresses = new ArrayList<Long>();

    public DiffusionAddress address;

    public DiffusionSolver diffusion_solver;

    public HashT<String, Chemical> chemicals = new HashT<String, Chemical>();

    /** Constructors **/
    public AbstractDiffusionNode(){
        loadAllWorldSubstances();
    }
    public AbstractDiffusionNode(double[] upperLeftCornerFront, double[] lowerRightCornerBack){
        address = new DiffusionAddress(Hosts.getLocalHost(), upperLeftCornerFront, lowerRightCornerBack);
        loadAllWorldSubstances();
    }
    public AbstractDiffusionNode(double[] upperLeftCornerFront, double[] lowerRightCornerBack, AbstractDiffusionNode parent_node, int child_id){
        address = new DiffusionAddress(Hosts.getLocalHost(), parent_node.getAddress().id, child_id, upperLeftCornerFront, lowerRightCornerBack);
        loadAllWorldSubstances();
    }

    public void loadAllWorldSubstances(){
        for(Chemical chemical : World.getInstance().getChemicals())
            if(chemical.isDiffusable())
                chemicals.put(chemical.getChemicalId(), chemical.getCopy());
    }

    public abstract void installLocally();

    /** Degradation, reactions and diffusion **/
    public abstract void degrade(double current_time);
    public abstract void react(double current_time);
    public abstract void solve();
    public abstract boolean touches(EnvironmentInterface environment_interface);
    public abstract double getCrossSection(EnvironmentInterface environment_interface);

    /** Add and remove neighbours **/
    protected void addNeighbour(DiffusionAddress neighbour_address){
        if(isLeaf()){
            neighbour_addresses.add(neighbour_address.id);
            return;
        }

        for(AbstractDiffusionNode sub_node : getSubNodes())
            if(neighbour_address.doIContainASideOfYou(sub_node.address) || sub_node.address.doIContainASideOfYou(neighbour_address))
                sub_node.addNeighbour(neighbour_address);
    }
    protected void removeNeighbour(DiffusionAddress a){
        if(isLeaf()){
            neighbour_addresses.remove(a.id);
            return;
        }

        for(AbstractDiffusionNode n : getSubNodes())
            n.removeNeighbour(a);
    }



    /** Add layer to diffusion grid **/
    public ArrayList<AbstractDiffusionNode> introduceLayer(){
        if(sub_nodes.size() > 0)
            return getSubNodes();

        sub_nodes.clear();

        ArrayList<AbstractDiffusionNode> newnodes = new ArrayList<AbstractDiffusionNode>(8);

        // half the dimensions
        double[] subnode_dimensions = Matrix.scalarMult(0.5, address.getDimensions());
        double[][] uls = new double[8][3];
        double[][] lbs = new double[8][3];
        for(int i = 0; i < 8; i++)
            uls[i] = address.getUpperLeftCornerFront().clone();


        uls[2][0] -= subnode_dimensions[0];

        uls[0][1] -= subnode_dimensions[1];

        uls[1][0] -= subnode_dimensions[0];
        uls[1][1] -= subnode_dimensions[1];


        uls[4][2] -= subnode_dimensions[2];

        uls[7][0] -= subnode_dimensions[0];
        uls[7][2] -= subnode_dimensions[2];


        uls[5][1] -= subnode_dimensions[1];
        uls[5][2] -= subnode_dimensions[2];


        uls[6][0] -= subnode_dimensions[0];
        uls[6][1] -= subnode_dimensions[1];
        uls[6][2] -= subnode_dimensions[2];

        for(int i = 0; i < 8; i++)
            lbs[i] = Matrix.subtract(uls[i], subnode_dimensions);

        for(int i = 0; i < 8; i++){
            AbstractDiffusionNode n = getNewInstance(uls[i], lbs[i], this, i);
            DiffusionNodeManager.getInstance().addDiffusionNode(n);
            newnodes.add(n);
            sub_nodes.add(n.address.id);
        }


        distributeChemicals(newnodes);
        updateNeighbours();
        return newnodes;
    }
    public ArrayList<AbstractDiffusionNode> introduceLayer2D(Axis constrained_axis){
        if(sub_nodes.size() > 0)
            return getSubNodes();

        sub_nodes.clear();

        ArrayList<AbstractDiffusionNode> newnodes = new ArrayList<AbstractDiffusionNode>(4);

        int a = 0 == constrained_axis.ordinal() ? 1 == constrained_axis.ordinal() ? 2 : 1 : 0;
        int b = 0 == a ? 1 == constrained_axis.ordinal() ? 2 : 1 : (0 == constrained_axis.ordinal() ? 1 == a ? 2 : 1 : 0);

        // half the dimensions
        double[] subnode_dimensions = Matrix.scalarMult(0.5, address.getDimensions());
        double[][] uls = new double[4][3];
        double[][] lbs = new double[4][3];
        for(int i = 0; i < 4; i++)
            uls[i] = address.getUpperLeftCornerFront().clone();

        subnode_dimensions[constrained_axis.ordinal()] = World.getInstance().getMaxBounds()[constrained_axis.ordinal()]*2;

        uls[0][a] -= subnode_dimensions[a];
        uls[1][b] -= subnode_dimensions[b];
        uls[2][a] -= subnode_dimensions[a];
        uls[2][b] -= subnode_dimensions[b];


        /*
        int index = 0;
        if(!isOnConstrainedAxis(index, constrained_axis))
            uls[2][0] -= subnode_dimensions[0];

        index = 1;
        if(!isOnConstrainedAxis(index, constrained_axis))
            uls[0][1] -= subnode_dimensions[1];

        index = 0;
        if(!isOnConstrainedAxis(index, constrained_axis))
            uls[1][0] -= subnode_dimensions[0];

        index = 1;
        if(!isOnConstrainedAxis(index, constrained_axis))
            uls[1][1] -= subnode_dimensions[1];*/


        for(int i = 0; i < 4; i++)
            lbs[i] = Matrix.subtract(uls[i], subnode_dimensions);

        for(int i = 0; i < 4; i++){
            AbstractDiffusionNode n = getNewInstance(uls[i], lbs[i], this, i);
            DiffusionNodeManager.getInstance().addDiffusionNode(n);
            newnodes.add(n);
            sub_nodes.add(n.address.id);
        }


        distributeChemicals(newnodes);
        updateNeighbours();
        return newnodes;
    }

    public boolean isOnConstrainedAxis(int index, Axis axis){
        return index == axis.ordinal();
    }
    public DiffusionAddress getID(){
        return getAddress();
    }

    protected abstract AbstractDiffusionNode getNewInstance(double[] upperLeftCornerFront, double[] lowerRightCornerBack, AbstractDiffusionNode i, int childnbr);
    protected abstract void distributeChemicals(ArrayList<AbstractDiffusionNode> newnodes);





    ///////////////////////////////////////////////////////////////////////////////
    ////////                Neighbours                                  ///////////
    ///////////////////////////////////////////////////////////////////////////////

    private void updateNeighbours(){
        for(DiffusionAddress sub_node_address : getSubNodeAddresses()){
            for(DiffusionAddress other_sub_node_address : getSubNodeAddresses()){
                if(sub_node_address.equals(other_sub_node_address))
                    continue;

                if(sub_node_address.doIContainASideOfYou(other_sub_node_address)){
                    AbstractDiffusionNode sub_node = DiffusionNodeManager.getInstance().getDiffusionNode(sub_node_address);
                    sub_node.addNeighbour(other_sub_node_address);
                }

            }
        }
        expandNeighbours();
        for(DiffusionAddress neighbour_address : getNeighbourAddresses()){
            if(neighbour_address.isLocal()){
                AbstractDiffusionNode neighbour_node = DiffusionNodeManager.getInstance().getDiffusionNode(neighbour_address);
                neighbour_node.removeNeighbour(address);
                for(DiffusionAddress this_sub_node_address : getSubNodeAddresses()){
                    if(this_sub_node_address.doIContainASideOfYou(neighbour_address) || neighbour_address.doIContainASideOfYou(this_sub_node_address)){
                        AbstractDiffusionNode this_sub_node = DiffusionNodeManager.getInstance().getDiffusionNode(this_sub_node_address);
                        neighbour_node.addNeighbour(this_sub_node_address);
                        this_sub_node.addNeighbour(neighbour_address);
                    }
                }
            }else{
                for(DiffusionAddress sub_node_address : getSubNodeAddresses()){
                    if(sub_node_address.doIContainASideOfYou(neighbour_address) || neighbour_address.doIContainASideOfYou(sub_node_address)){

                        AbstractDiffusionNode sub_node = DiffusionNodeManager.getInstance().getDiffusionNode(sub_node_address);
                        sub_node.addNeighbour(neighbour_address);
                    }

                }
            }
        }
        neighbour_addresses = null;
    }


    public ArrayList<DiffusionAddress> getNeighboursAddresses(){
        if(neighbour_addresses == null)
            return new ArrayList<DiffusionAddress>();
        return getNeighbourAddresses();
    }


    protected ArrayList<DiffusionAddress> getNeighbourAddresses(){
        if(neighbour_addresses == null)
            return null;
        return DiffReg.getInstance().get(neighbour_addresses);
    }


    public ArrayList<AbstractDiffusionNode> getNeighbourNodes(){
        if(neighbour_addresses == null)
            return new ArrayList<AbstractDiffusionNode>();

        return DiffusionNodeManager.getInstance().getDiffusionNodes(new ArrayList<Long>(neighbour_addresses));
    }

    protected ArrayList<DiffusionAddress> getSubNodeAddresses(){
        return DiffReg.getInstance().get(sub_nodes);
    }

    public void checkNeighbours(){
        if(!isLeaf())
            return;

        ArrayList<Long> new_neighbours = new ArrayList<Long>();
        for(long neighbour_address : neighbour_addresses){

            DiffusionAddress neighbour_diffusion_address = DiffReg.getInstance().get(neighbour_address);
            if(neighbour_diffusion_address != null){
                if(DiffusionNodeManager.getInstance().containsLocally(neighbour_diffusion_address)){
                    new_neighbours.add(neighbour_address);
                    continue;
                }
                //	ShowConsoleOutput.println("not local contained but remote?");
                if(DiffusionNodeManager.getInstance().contains(neighbour_diffusion_address)){
                    new_neighbours.add(neighbour_address);
                    continue;
                }
            }

            OutD.println("not remote nor local so find it." + neighbour_diffusion_address.getOctId());

            for(DiffusionAddress diffusion_address : DiffReg.getInstance().getMyChildern(neighbour_address)){
                if(address.doIContainASideOfYou(diffusion_address) || diffusion_address.doIContainASideOfYou(address))
                    DiffusionNodeManager.getInstance().getDiffusionNode(diffusion_address);
                new_neighbours.add(diffusion_address.id);
            }
        }
        this.neighbour_addresses = new_neighbours;
    }

    public void expandNeighbours(){
        boolean finished = false;
        while(!finished){
            finished = true;
            for(DiffusionAddress neighbour_address : getNeighbourAddresses()){
                if(!neighbour_address.isLocal())
                    continue;
                AbstractDiffusionNode d_r = DiffusionNodeManager.getInstance().getDiffusionNode(neighbour_address);
                if(!d_r.isLeaf()){
                    neighbour_addresses.remove(neighbour_address.id);
                    for(DiffusionAddress diffusion_address : d_r.getSubNodeAddresses())
                        if(diffusion_address.doIContainASideOfYou(address))
                            neighbour_addresses.add(diffusion_address.id);
                    finished = false;
                }
            }
        }
    }



    ///////////////////////////////////////////////////////////////////////////////
    ////////                Chemical concentrations                    ///////////
    ///////////////////////////////////////////////////////////////////////////////

    public double getSheppardConcentration(String substance_id, double[] pos){
        if(sub_nodes.size() == 0)
            return getChemicalConcentrationInterpolated(substance_id, pos);

        for(DiffusionAddress a : getSubNodeAddresses()){
            AbstractDiffusionNode d = DiffusionNodeManager.getInstance().getDiffusionNode(a);
            if(d.address.containsCoordinates(pos))
                return d.getSheppardConcentration(substance_id, pos);
        }
        return 0.0;
    }

    public double getConcentration(String chemical_id, double[] position){
        if(sub_nodes.size() == 0)
            return getChemicalConcentration(chemical_id);

        for(DiffusionAddress a : getSubNodeAddresses()){
            AbstractDiffusionNode d = DiffusionNodeManager.getInstance().getDiffusionNode(a);
            if(d.address.containsCoordinates(position))
                return d.getConcentration(chemical_id, position);
        }
        return 0.0;
    }

    public Chemical getChemical(String chemical_id, double[] position){
        if(sub_nodes.size() == 0)
            return getChemical(chemical_id);

        for(DiffusionAddress a : getSubNodeAddresses()){
            AbstractDiffusionNode d = DiffusionNodeManager.getInstance().getDiffusionNode(a);
            if(d.address.containsCoordinates(position))
                return d.getChemical(chemical_id, position);
        }
        return null;

    }

    ///////////////////////////////////////////////////////////////////////////////
    ////////                Chemical gradients                         ///////////
    ///////////////////////////////////////////////////////////////////////////////

    protected abstract double[] getChemicalGradient(String id, double[] pos);

    public double[] getGradient(String substanceid, double[] pos){
        if(isLeaf())
            return getChemicalGradient(substanceid, pos);

        for(AbstractDiffusionNode d : DiffusionNodeManager.getInstance().getDiffusionNodes(sub_nodes))
            if(d.address.containsCoordinates(pos))
                return d.getGradient(substanceid, pos);

        return new double[]{0, 0, 0};
    }



    ///////////////////////////////////////////////////////////////////////////////
    ////////                Chemical quantities                        ///////////
    ///////////////////////////////////////////////////////////////////////////////

    public void changeChemicalQuantity(String chemical_id, double deltaD, double[] pos){
        if(isLeaf()){
            changeChemicalQuantity(chemical_id, deltaD);
            return;
        }
        for(AbstractDiffusionNode d : DiffusionNodeManager.getInstance().getDiffusionNodes(sub_nodes)){
            if(d.address.containsCoordinates(pos)){
                d.changeChemicalQuantity(chemical_id, deltaD, pos);
                return;
            }
        }
    }

    public void setChemicalQuantity(String chemical_id, double deltaD, double[] pos){
        if(isLeaf()){
            setChemicalQuantity(chemical_id, deltaD);
            return;
        }
        for(AbstractDiffusionNode d : DiffusionNodeManager.getInstance().getDiffusionNodes(sub_nodes)){
            if(d.address.containsCoordinates(pos)){
                d.setChemicalQuantity(chemical_id, deltaD, pos);
                return;
            }
        }
    }


    public void setConcentration(String chemical_id, double concentration, double[] position){
        if(isLeaf()){
            setChemicalConcentration(chemical_id, concentration);
            return;
        }
        for(AbstractDiffusionNode d : DiffusionNodeManager.getInstance().getDiffusionNodes(sub_nodes)){
            if(d.address.containsCoordinates(position)){
                d.setConcentration(chemical_id, concentration, position);
                return;
            }
        }
    }

    public AbstractDiffusionNode getDiffusionNodeByPosition(double[] position){
        if(isLeaf())
            return this;

        for(AbstractDiffusionNode d : DiffusionNodeManager.getInstance().getDiffusionNodes(sub_nodes)){
            if(d.address.containsCoordinates(position)){
                return d.getDiffusionNodeByPosition(position);

            }
        }
        return null;
    }



    ///////////////////////////////////////////////////////////////////////////////
    ////////            Subclass substance implementation               ///////////
    ///////////////////////////////////////////////////////////////////////////////

    public abstract void changeChemicalQuantity(String chemical_id, double deltaD);
    public abstract void setChemicalQuantity(String chemical_id, double quantity);
    public abstract void setChemicalConcentration(String chemical_id, double concentration);
    public abstract double getChemicalConcentration(String substanceID);
    public abstract double getChemicalConcentrationInterpolated(String substanceID, double[] pos);
    public abstract Chemical getChemical(String id);
    public abstract HashT<String, Double> getAllQuantities();
    public abstract HashT<String, Chemical> getChemicals();
    public abstract void applyCalculations();


    ///////////////////////////////////////////////////////////////////////////////
    ////////              Introduce layers                              ///////////
    ///////////////////////////////////////////////////////////////////////////////

    public void introduceLayersTillResolution(double resolution){
        if(address.getSize() > resolution)
            for(AbstractDiffusionNode n : introduceLayer())
                n.introduceLayersTillResolution(resolution);
    }

    /**
     * Recursively split the diffusion grid, 'i' times (thus i is the binary depth)
     **/
    public void introduceLayersToDepth(int i){

        if(World.getInstance().getPhysicsSolver().is2D()){
            introduceLayersToDepth2D(i, World.getInstance().getPhysicsSolver().getAxis());
            return;
        }

        // BASE CASE: if no more layers to introduce, exit
        if(i-- < 1)
            return;

        // if this node is a leaf, add a new layer
        if(isLeaf())
            introduceLayer();

        // if this node is not a leaf, split each of its children i-1 times
        for(AbstractDiffusionNode n : DiffusionNodeManager.getInstance().getDiffusionNodes(sub_nodes))
            n.introduceLayersToDepth(i);


    }

    /**
     * Recursively split the diffusion grid, 'i' times (thus i is the binary depth)
     **/
    public void introduceLayersToDepth2D(int i, Axis axis){

        // BASE CASE: if no more layers to introduce, exit
        if(i-- < 1)
            return;

        // if this node is a leaf, add a new layer
        if(isLeaf())
            introduceLayer2D(axis);

        // if this node is not a leaf, split each of its children i-1 times
        for(AbstractDiffusionNode n : DiffusionNodeManager.getInstance().getDiffusionNodes(sub_nodes))
            n.introduceLayersToDepth2D(i, axis);


    }


    ///////////////////////////////////////////////////////////////////////////////
    ////////              State                                         ///////////
    ///////////////////////////////////////////////////////////////////////////////

    public boolean isCubic(){
        double[] dimensions = address.getDimensions();
        double width = dimensions[0];

        if(dimensions[1] != width || dimensions[2] != width)
            return false;
        return true;
    }

    public boolean isLeaf(){
        if(sub_nodes == null)
            return true;
        return sub_nodes.size() == 0;
    }



    ///////////////////////////////////////////////////////////////////////////////
    ////////              Addresses                                     ///////////
    ///////////////////////////////////////////////////////////////////////////////

    public void getAllAddresses(ArrayList<DiffusionAddress> addresses){
        addresses.add(new DiffusionAddress(getAddress()));
        if(sub_nodes != null)
            for(DiffusionAddress b : getSubNodeAddresses())
                if(b.isLocal())
                    DiffusionNodeManager.getInstance().getDiffusionNode(b).getAllAddresses(addresses);
    }

    public DiffusionAddress getAddress(){
        return address;
    }

    public boolean contains(double[] position){
        return address.containsCoordinates(position);
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Subnodes                    ////////////////////
    ////////////////////////////////////////////////////////////////////////

    public AbstractDiffusionNode getSubNode(int i){
        return DiffusionNodeManager.getInstance().getDiffusionNode(DiffReg.getInstance().get(sub_nodes.get(i)));
    }

    public ArrayList<AbstractDiffusionNode> getLocalSubnodes(){
        return DiffusionNodeManager.getInstance().getLocalDiffusionNodes(sub_nodes);
    }

    public ArrayList<AbstractDiffusionNode> getSubNodes(){
        return DiffusionNodeManager.getInstance().getDiffusionNodes(sub_nodes);
    }

    public ArrayList<AbstractDiffusionNode> getAllSubnodes(){
        ArrayList<AbstractDiffusionNode> temp = new ArrayList<AbstractDiffusionNode>();
        temp.add(this);
        for(AbstractDiffusionNode abstractDiffusionNode : this.getSubNodes())
            temp.addAll(abstractDiffusionNode.getAllSubnodes());
        return temp;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Resistance                  ////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void setResistance(double resistance){
        this.resistance = resistance;
    }
    public double getResistance(){
        return resistance;
    }

    public void setDiffusionSolver(DiffusionSolver diffusionSolver){
        this.diffusion_solver = diffusionSolver;
    }

    public abstract int getNodeId();
    public void print(){
        print("");
    }
    public void print(String ident){
        OutD.println(ident + " BooleanNetworkNode : " + this.address.id);
        if(this.neighbour_addresses != null){
            String temp = ident + "   neighbours:";

            for(DiffusionAddress n : this.getNeighbourAddresses()){
                temp += n.id + " ";
            }
            OutD.println(temp);
        }
        if(sub_nodes.size() > 0){
            for(DiffusionAddress a : getSubNodeAddresses()){
                if(a.isLocal()){
                    AbstractDiffusionNode node = DiffusionNodeManager.getInstance().getDiffusionNode(a);
                    node.print(ident + "   ");
                }
            }
        }
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Utility                     ////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public double getVolume(){
        return address.getVolume();
    }

    public void checkDiffusionHirarchie(){
        if(sub_nodes == null)
            return;
        for(DiffusionAddress a : getSubNodeAddresses()){
            DiffusionNodeManager.getInstance().getDiffusionNode(a).checkDiffusionHirarchie();
        }
    }


    /** Gets all of the cells within the diffusion node voxel **/
    public ArrayList<iAgent> getCells(){
        double[] center = getAddress().getCenter();
        ArrayList<iAgent> cells = new ArrayList<>();

        AbstractPartitionManager partition_manager = PartitionManagerResolver.I().getByCoordinate(center);
        for(PhysicalNode node : partition_manager.getPhysicalNodes()){
            if(!node.isGeometric())
                continue;

            if(getAddress().containsCoordinates(node.getSoNodePosition())){

                cells.add((iAgent) ((Geometry) node).getAgent());
            }
        }
        return cells;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{

        // deserialize address
        address = new DiffusionAddress();
        address.deserialize(is);

        // deserialize neighbours
        int num_of_neighbours = is.readInt();
        neighbour_addresses = new ArrayList<>();
        for(int i = 0; i < num_of_neighbours; i++){
            DiffusionAddress d = new DiffusionAddress();
            d.deserialize(is);
            neighbour_addresses.add(d.id);
        }

        // deserialize snodes
        int num_of_snodes = is.readInt();
        sub_nodes = new ArrayList<>(8);
        for(int i = 0; i < num_of_snodes; i++){
            DiffusionAddress d = new DiffusionAddress();
            d.deserialize(is);
            sub_nodes.add(d.id);
        }
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{

        // serialize address
        address.serialize(os);

        // serialize nbours
        if(neighbour_addresses != null){
            os.writeInt(neighbour_addresses.size());
        }else{
            os.writeInt(0);
        }
        if(neighbour_addresses != null){
            for(DiffusionAddress d : getNeighbourAddresses()){
                d.serialize(os);
            }
        }


        // serialize snodes
        if(sub_nodes != null){
            os.writeInt(sub_nodes.size());
        }else{
            os.writeInt(0);
        }
        if(sub_nodes != null){
            for(DiffusionAddress d : getSubNodeAddresses()){
                d.serialize(os);
            }
        }

    }


}

