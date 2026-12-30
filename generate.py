from pathlib import Path as P
import re
s=P('ui/home.html').read_text()
P('build/ui.js').write_text(re.search(r'<script>(.*)</script>',s,re.S)[1])
P('assets/home.html').write_text(s)
