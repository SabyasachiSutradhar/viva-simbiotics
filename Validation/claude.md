
The goal of this session is to validate Simbiotic Rust implementation with clean validations.

Instructions for AI agent. 
Read the paper in:/Users/sabyasachisutradhar/Projects/AgmonLab/viva-simbiotics/Ref/acssynbio.6b00315.pdf
Read this everytime the session loads. I want Pytohn codes for every validation along with data and plots. The simulation configuration will change based on the type of valiodation we are doing. The header of all codes should clearly state the goals and methods used.  
For each process create separate nested folders structure to save the codes, data, and figures. Create all codes in Python and figures in editable svg format. 

Remember validation is a four step process: 1. Simple model construction to focus of one process. 2. generate data through Python 3. Plot and compare the results. 4 write a small paper like write-up explaing goal, method and conclusion.


I want to run validations for the following processes:

1.Diffusion: 
Create a large box and put one single spherical bacterium inside it (I want no boundary effect). Let it diffuse for a while and save its center postions as a function of time in a csv file. Do this for 10 different samples with differnt random seeds. Then, measure MSD to calculate the diffusion coefficient and compare this with expected diffusion coeficient. Repeat this process for three different bacteria sizes (1 um, 2 um and 3 um radii). Plot , average MSD with fits for these, and final diffusion coeffcient comparisons.

2.Boundary conditions:
Put few spherical bacteria inside a box (ignore bacteria bacteria collision for this test). Then figure out proper quantification method to show the effect of the boundary for all boundary conditions.


Like the previous cases, use a bare-bone simplistic models to validate the following individual processes. Clearly document the goals and how you are implementing it.  

3. Cell-Cell adhesion:

4. Cell growth and division (using simple Monod kinetics):

5. Active motility and chemotaxis:


6. EPS:

