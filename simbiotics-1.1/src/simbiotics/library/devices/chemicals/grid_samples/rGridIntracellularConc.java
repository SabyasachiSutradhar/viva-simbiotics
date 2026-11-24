package simbiotics.library.devices.chemicals.grid_samples;

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.interfaces.iAgent;

import java.util.ArrayList;

/**
 * Created by jonny on 02/09/17.
 */
public class rGridIntracellularConc extends rGridChemicalSampler {

    public rGridIntracellularConc(){
        this(null, false);
    }
    public rGridIntracellularConc(String substance_id){
        this(substance_id, false);
    }
    public rGridIntracellularConc(String substance_id, boolean interpolated){
        super(substance_id, interpolated);
    }

    public double execute(String chemical_id, double[] position){
        ArrayList<iAgent> cells = null;
        ArrayList<AbstractDiffusionNode> diffusion_nodes = DiffusionNodeManager.getInstance().getAllDiffusionLeaves();

        for(AbstractDiffusionNode diffusion_node : diffusion_nodes)
            if(diffusion_node.contains(position))
                cells = diffusion_node.getCells();

        double total = 0;
        int n = 0;
        if(cells == null)
            return 0.0;

        for(iAgent cell : cells){
            Chemical chemical = cell.getGeometry().getIntracellularChemicals().get(chemical_id);
            if(chemical == null)
                continue;

            total += chemical.getFutureQuantity();
            n++;
        }

        double result = total / n;
        return Double.isNaN(result) ? 0.0 : result;
    }


    public String getName(){
        return "extracellular_concentration";
    }
}
