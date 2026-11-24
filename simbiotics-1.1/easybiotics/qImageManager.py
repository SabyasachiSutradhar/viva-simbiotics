import glob, os
from kivy.uix.image import Image

class qImageManager(object):
	
	easybiotics_image = "../resources/simbiotics_transparent_inverted.png"
	easybiotics_logo = "../resources/simbiotics.png"
	
	def __init__(self, screen):
		self.screen = screen
		self.images = {}
		self.walkthrough_images = {}
		self.path =  "resources/images/modules/"
		self.tutorials_dir = "resources/images/tutorials/images/scaled/"
		self.extension_type = "png"
			
	def loadDefault(self):
		cwd = os.getcwd()
		os.chdir(self.tutorials_dir)
		for file in glob.glob("*."+self.extension_type):
			self.walkthrough_images[file.replace("."+self.extension_type	,"")] = "../"+self.tutorials_dir+file
		os.chdir(cwd)
		
		for part_id, image_path in self.walkthrough_images.iteritems():
			Image(source=image_path)
	
	def getWidgetImage(self, module_id, mode=None):
		if not mode:
			return 	"../resources/images/widgets/"+module_id+".png"
		else:
			return 	"../resources/images/widgets/"+module_id+"_"+mode+".png"
			
		
	def getImage(self, module_id, module_name=None):
		if module_id == "default":
			return "../resources/icon_transparent.png"
		if module_id == "easybiotics_image":
			return easybiotics_image
		if "_" in module_id:
			tokens = module_id.split("_")
			stripped_name = ""
			for i in range(len(tokens)):
				if tokens[i].isdigit():
					break
				stripped_name += tokens[i] +"_"
			module_id = stripped_name[:-1]
			
		image_path = self.path+module_id+".png"
		return image_path

	def getWalkthroughImage(self, part_id):
		image_file = self.walkthrough_images.get(part_id)
		if not image_file:
			return easybiotics_image
		return image_file
