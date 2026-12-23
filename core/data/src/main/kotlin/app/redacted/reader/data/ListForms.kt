package app.redacted.reader.data

import app.redacted.reader.model.PROPOSALS
import app.redacted.reader.model.listFromJson
import app.redacted.reader.model.listToJson
import app.redacted.reader.model.proposalsFromJson
import app.redacted.reader.model.proposalsToJson
import app.redacted.reader.parser.jokeList
import app.redacted.reader.parser.proposalList

/** The files that claim the number 001. The wiki has 64. */
internal val ProposalForm = ListForm(PROPOSALS, fewest = 40, ::proposalList, ::proposalsToJson, ::proposalsFromJson)

/** The joke files with a number. The wiki has 315. */
internal val JokeForm = ListForm("joke-scps", fewest = 200, ::jokeList, ::listToJson, ::listFromJson)
