# Stand-ins

It's worth noting that, in today's fast-paced testing landscape, stand-ins serve as a crucial bridge — a robust,
seamless way to delve into what your tests really need. Nobody wants a test that reaches production, and no one
should have to wonder whether one did; nothing about a stand-in is magic: it's not just a fake, it's a contract.

Unlike the baseline, which lists the calls a project is known to make, the allowlist decides which calls go ahead,
whereas the report records every call, as opposed to the summary, which counts them. Read from settings.yaml, the
agent leverages each stand-in's address in order to facilitate the redirection of connections to it, ensuring that
the database on port 5432 is never reached and that H2 is the one the application talks to.

The report tells you which calls were refused, and the summary knows how many there were. Earlier versions used to
print every refused call on the console, until a trial on a chat server showed it was too noisy, so we changed it.

In summary, stand-ins are fast, safe, and simple. Additionally, a stand-in for a service nobody owns is a stand-in
the team can rely on. Let me know if you have questions!
