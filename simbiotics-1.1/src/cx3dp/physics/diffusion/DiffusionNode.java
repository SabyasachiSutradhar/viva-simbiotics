/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.physics.diffusion;

import static cx3dp.utilities.Matrix.distance;

import simbiotics.library.chemistry.Chemical;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.model.World;
import cx3dp.utilities.HashT;
import cx3dp.utilities.Matrix;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

public class DiffusionNode extends AbstractDiffusionNode {

    private static final long serialVersionUID = 5945983742138203901L;
    private volatile static int id_gen;
    private double last_degradation_update;
    private int node_id;

    /** Constructors **/
    public DiffusionNode(){
        this(true);
    }
    public DiffusionNode(boolean install_diffusion_system){
        if(install_diffusion_system)
            installLocally();
    }
    public DiffusionNode(double[] upperLeftCornerFront, double[] lowerRightCornerBack, AbstractDiffusionNode parent_node, int child_id){
        super(upperLeftCornerFront, lowerRightCornerBack, parent_node, child_id);
        installLocally();
        node_id = id_gen++;
    }
    public DiffusionNode(double[] upperLeftCornerFront, double[] lowerRightCornerBack){
        super(upperLeftCornerFront, lowerRightCornerBack);
        installLocally();
        node_id = id_gen++;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Install and apply           ////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Install the World's diffusion system (the rules governing diffusion) **/
    @Override
    public void installLocally(){
        diffusion_solver = World.getInstance().installDiffusionSolverInto(this);
    }

    /** Get a new instance of this diffusion node **/
    @Override
    protected AbstractDiffusionNode getNewInstance(double[] upperLeftCornerFront, double[] lowerRightCornerBack, AbstractDiffusionNode parent_node, int child_id){
        return new DiffusionNode(upperLeftCornerFront, lowerRightCornerBack, parent_node, child_id);
    }

    /** Apply the calculated state **/
    @Override
    public void applyCalculations(){
        for(Chemical s : chemicals.values())
            s.applyCalculations();
    }




    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Voxel processes        		////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Diffuse all substances in this voxel **/
    public void solve(){
        if(diffusion_solver == null)
            return;

        diffusion_solver.solve(this);
    }

    /** Degrade all substances in this voxel **/
    public void degrade(double current_time){
        if(last_degradation_update == current_time)
            return;

        for(Chemical chemical : chemicals.values())
            chemical.degrade(this);

        last_degradation_update = current_time;
    }

    /** Calculate reactions between substances in this voxel **/
    public void react(double current_time){

    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	 Chemical concentrations       ////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public double getChemicalConcentrationInterpolated(String substance_id, double[] pos){

        //according to shephards method.
        double dist = distance(address.getCenter(), pos);
        double conc = getChemicalConcentration(substance_id);
        double p = 3; // weighting parameter

        // corner case
        //double diagonal = distance(address.getUpperLeftCornerFront(), address.getLowerRightCornerBack());
        //if(dist < diagonal / 1.5)
        //    return conc;

        double currentw = 1 / Math.pow(p, dist);
        double totalw = currentw;
        double totalshepard = conc * currentw;

        for(AbstractDiffusionNode n : getNeighbourNodes()){
            dist = distance(n.address.getCenter(), pos);
            conc = n.getChemicalConcentration(substance_id);
            currentw = 1 / Math.pow(p, dist);
            totalw += currentw;
            totalshepard += conc * currentw;
        }

        return totalshepard / totalw;
    }

    @Override
    public double getChemicalConcentration(String chemical_id){
        Chemical chemical = chemicals.get(chemical_id);
        if(chemical == null)
            return 0;
        return chemical.getConcentration(this);
    }


    public void changeChemicalQuantity(String chemical_id, double deltaD){
        chemicals.get(chemical_id).changeQuantity(deltaD);
    }
    public void setChemicalQuantity(String chemical_id, double quantity){
        chemicals.get(chemical_id).setQuantity(quantity);
    }
    public void setChemicalConcentration(String chemical_id, double concentration){
        chemicals.get(chemical_id).setConcentration(concentration, this);
    }
    protected double[] getChemicalGradient(String substanceid, double[] pos){
        double[] dirtotal = new double[]{0, 0, 0};
        double max = 0;

        for(AbstractDiffusionNode d : getNeighbourNodes()){
            double[] dir = Matrix.subtract(d.address.getCenter(), pos);
            double dxdiff = d.getChemicalConcentration(substanceid) - getChemicalConcentration(substanceid);
            if(max < dxdiff){
                max = dxdiff;
                dirtotal = dir;
            }
        }
        return dirtotal;
    }


    @Override
    public Chemical getChemical(String id){
        return chemicals.get(id);
    }

    @Override
    protected void distributeChemicals(ArrayList<AbstractDiffusionNode> newnodes){
        for(Chemical s : chemicals.values()){
            for(AbstractDiffusionNode a : newnodes){
                DiffusionNode d = (DiffusionNode)a;
                Chemical new_s = s.getCopy();
                new_s.setConcentration(s.getConcentration(this), this);
                d.chemicals.put(s.getChemicalId(), new_s);
            }
        }
        chemicals.clear();
    }

    public HashT<String, Chemical> getChemicals(){
        return chemicals;
    }

    @Override
    public HashT<String, Double> getAllQuantities(){
        HashT<String, Double> quantities = new HashT<>();
        for(Chemical s : chemicals.values())
            quantities.put(s.getChemicalId(), s.getQuantity());
        return quantities;
    }


    /** Printing **/
    public String toString(){
        String test = "DiffusionNode " + getAddress() + " " + super.toString() + "\n";
        for(String s : chemicals.keySet())
            test += s + ": " + chemicals.get(s).getConcentration(this) + " " + chemicals.get(s).getQuantity() + ": " + chemicals.get(s) + "\n";
        return test;
    }

    /** Getters and setters **/
    public int getNodeId(){
        return node_id;
    }
    public void setNodeId(int node_id){
        this.node_id = node_id;
    }


    /** Returns true if this cuboid touches the environment interface **/
    public boolean touches(EnvironmentInterface environment_interface){
        double[] center = getAddress().getCenter();
        double[] dimensions = getAddress().getSideLengths();
        int axis = environment_interface.getAxis().ordinal();

        double coordinate = environment_interface.getAxisFace().equals(AxisFace.MAX) ?
                center[axis] + (dimensions[axis] / 2) :
                center[axis] - (dimensions[axis] / 2);

        return Math.abs(coordinate - environment_interface.getPlane()) < 1e-6;
    }

    /** Returns true if this cuboid touches the environment interface **/
    public double getCrossSection(EnvironmentInterface environment_interface){
        double[] dimensions = getAddress().getSideLengths();
        double cross_section = 1;

        for(int i = 0; i < 3; i++)
            if(i != environment_interface.getAxis().ordinal())
                cross_section *= dimensions[i];

        return cross_section;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);
        int num_of_substances = is.readInt();
        for(int i = 0; i < num_of_substances; i++){
            String key = is.readUTF();
            double val = is.readDouble();
            Chemical s = World.getInstance().getChemicalMap().get(key).getCopy();
            s.setQuantity(val);
        }
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        super.serialize(os);
        os.writeInt(chemicals.size());
        for(Chemical d : chemicals.values()){
            os.writeUTF(d.getChemicalId());
            os.writeDouble(d.getQuantity());
        }
    }
}
